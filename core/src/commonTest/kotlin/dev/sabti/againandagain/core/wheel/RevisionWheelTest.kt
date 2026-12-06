package dev.sabti.againandagain.core.wheel

import app.cash.sqldelight.db.SqlDriver
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.SAMPLE_CARDS
import dev.sabti.againandagain.core.card.problems
import dev.sabti.againandagain.core.card.sampleNewCard
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant

class RevisionWheelTest {
    private val driver: SqlDriver = createTestSqlDriver()
    private val clock = TestClock(DAY_ONE)
    private var lastId = 0

    @AfterTest
    fun closeDriver() {
        driver.close()
    }

    @Test
    fun textAndScheduleChangesHaveIndependentTimes() = runWheelTest { wheel ->
        val initial = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        clock.advanceBy(1.hours)
        val reviewed = assertIs<ReviewResult.Reviewed>(wheel.review(initial.id, Recall.REMEMBERED)).card
        assertEquals(initial.textsChangedAt, reviewed.textsChangedAt)
        assertEquals(clock.now(), reviewed.scheduleChangedAt)

        clock.advanceBy(1.hours)
        val edited = assertIs<EditCardResult.Edited>(wheel.edit(initial.id, sampleNewCard().copy(topic = "SQL"))).card
        assertEquals(clock.now(), edited.textsChangedAt)
        assertEquals(reviewed.scheduleChangedAt, edited.scheduleChangedAt)

        clock.advanceBy(1.hours)
        val corrected = assertIs<CorrectReviewResult.Corrected>(wheel.correctLastReview(initial.id, Recall.FORGOT)).card
        assertEquals(edited.textsChangedAt, corrected.textsChangedAt)
        assertEquals(clock.now(), corrected.scheduleChangedAt)
        assertEquals(reviewed.reviews.single().reviewedAt, corrected.reviews.single().reviewedAt)
    }

    @Test
    fun successiveChangesInOneMillisecondStillAdvanceTheirChangeTime() = runWheelTest { wheel ->
        val initial = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        wheel.review(initial.id, Recall.REMEMBERED)
        val corrected = assertIs<CorrectReviewResult.Corrected>(wheel.correctLastReview(initial.id, Recall.FORGOT)).card
        assertEquals(DAY_ONE + 2.milliseconds, corrected.scheduleChangedAt)
        assertEquals(DAY_ONE, corrected.textsChangedAt)
    }

    @Test
    fun cardGoesThroughTheWholeCycleUntilItIsLearned() = runWheelTest { wheel ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card

        // Saved on 1 December: it waits one day before joining the wheel.
        assertEquals(CardStatus.WAITING, card.statusAt(clock.now()))
        assertNull(wheel.next())
        clock.advanceBy(1.days - 1.milliseconds)
        assertNull(wheel.next())
        clock.advanceBy(1.milliseconds)
        assertEquals(card.id, wheel.next()?.id)

        // Each remembered review moves it up the ladder: 3, 7, 14, 30, then 60 days.
        for (gap in listOf(3.days, 7.days, 14.days, 30.days, 60.days)) {
            wheel.review(card.id, Recall.REMEMBERED)
            assertNull(wheel.next())
            clock.advanceBy(gap - 1.hours)
            assertNull(wheel.next())
            clock.advanceBy(1.hours)
            assertEquals(card.id, wheel.next()?.id)
        }

        // Remembered at the end of the 60-day gap: learned, and off the wheel.
        val learned = assertIs<ReviewResult.Reviewed>(wheel.review(card.id, Recall.REMEMBERED)).card
        assertEquals(CardSchedule.Learned(clock.now()), learned.schedule)
        assertEquals(6, learned.reviews.size)
        assertNull(wheel.next())
        assertEquals(learned, wheel.find(card.id))
    }

    @Test
    fun forgottenCardComesBackTheNextDayAndClimbsAgain() = runWheelTest { wheel ->
        val card = addAndWaitUntilDue(wheel)
        wheel.review(card.id, Recall.REMEMBERED)
        clock.advanceBy(3.days)

        wheel.review(card.id, Recall.FORGOT)

        assertNull(wheel.next())
        clock.advanceBy(1.days)
        assertEquals(card.id, wheel.next()?.id)
        val again = assertIs<ReviewResult.Reviewed>(wheel.review(card.id, Recall.REMEMBERED)).card
        assertEquals(CardSchedule.Active(nextReviewAt = clock.now() + 3.days, ladderStep = 1), again.schedule)
    }

    @Test
    fun wheelPointsAtTheLongestWaitingCardFirst() = runWheelTest { wheel ->
        val first = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard(topic = "First"))).card
        clock.advanceBy(2.hours)
        val second = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard(topic = "Second"))).card
        clock.advanceBy(2.days)

        assertEquals(listOf(first.id, second.id), wheel.due().map { it.id })

        wheel.review(first.id, Recall.REMEMBERED)
        assertEquals(second.id, wheel.next()?.id)
    }

    @Test
    fun dueTodayIncludesCardsDueLaterTodayInTheLocalTimeZone() = runWheelTest { wheel ->
        // Saved on 1 December at 10:00 UTC, due on 2 December at 10:00 UTC.
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        clock.current = Instant.parse("2026-12-02T07:00:00Z")

        assertNull(wheel.next())
        assertEquals(listOf(card.id), wheel.dueToday(utcOffset = 1.hours).map { it.id })
        // At 07:00 UTC it is still 1 December in New York, so the card is not due "today" there.
        assertEquals(emptyList(), wheel.dueToday(utcOffset = (-8).hours))
    }

    @Test
    fun searchFindsStoredCardsByKeyword() = runWheelTest { wheel ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        wheel.add(
            sampleNewCard(
                topic = "SQL",
                question = "What is a covering index?",
                answer = "An index with every column.",
            ),
        )

        assertEquals(listOf(card.id), wheel.search(listOf("propagation", "requires_new")).map { it.id })
    }

    @Test
    fun newCardsUseTheJoinDelayFromTheSettings() = runWheelTest { wheel ->
        assertEquals(1.days, wheel.joinDelay())

        assertEquals(JoinDelayResult.Saved(2.hours), wheel.setJoinDelay(2.hours))
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card

        assertEquals(DAY_ONE + 2.hours, card.joinsWheelAt)
        assertEquals(2.hours, wheel.joinDelay())
    }

    @Test
    fun joinDelayOutOfRangeIsNotSaved() = runWheelTest { wheel ->
        assertEquals(JoinDelayResult.OutOfRange, wheel.setJoinDelay(31.days))
        assertEquals(JoinDelayResult.OutOfRange, wheel.setJoinDelay((-1).hours))
        assertEquals(1.days, wheel.joinDelay())
    }

    @Test
    fun reminderSettingsAreSavedUnlessTheTimeIsInvalid() = runWheelTest { wheel ->
        val evening = ReminderSettings(isEnabled = true, minuteOfDay = 20 * 60)

        assertEquals(ReminderSettingsResult.Saved(evening), wheel.setReminderSettings(evening))
        assertEquals(ReminderSettingsResult.InvalidTime, wheel.setReminderSettings(evening.copy(minuteOfDay = 1440)))
        assertEquals(evening, wheel.reminderSettings())
    }

    @Test
    fun editedCardKeepsItsPlaceOnTheWheel() = runWheelTest { wheel ->
        val card = addAndWaitUntilDue(wheel)
        wheel.review(card.id, Recall.REMEMBERED)
        val before = wheel.find(card.id)

        val result = wheel.edit(
            card.id,
            sampleNewCard(question = "What does REQUIRES_NEW do to the outer transaction?"),
        )

        val edited = assertIs<EditCardResult.Edited>(result).card
        assertEquals("What does REQUIRES_NEW do to the outer transaction?", edited.question)
        assertEquals(before?.schedule, edited.schedule)
        assertEquals(before?.reviews, edited.reviews)
        assertEquals(edited, wheel.find(card.id))
    }

    @Test
    fun editWithBlankTextsSavesNothing() = runWheelTest { wheel ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card

        assertEquals(
            EditCardResult.Invalid(listOf(NewCardProblem.BLANK_QUESTION)),
            wheel.edit(card.id, sampleNewCard(question = "")),
        )
        assertEquals(card, wheel.find(card.id))
    }

    @Test
    fun deletedCardLeavesTheWheel() = runWheelTest { wheel ->
        val card = addAndWaitUntilDue(wheel)

        assertEquals(DeleteCardResult.Deleted, wheel.delete(card.id))

        assertNull(wheel.find(card.id))
        assertNull(wheel.next())
        assertEquals(DeleteCardResult.CardNotFound, wheel.delete(card.id))
        assertEquals(EditCardResult.CardNotFound, wheel.edit(card.id, sampleNewCard()))
    }

    @Test
    fun invalidCardIsNotSaved() = runWheelTest { wheel ->
        val result = wheel.add(sampleNewCard(answer = " "))

        assertEquals(AddCardResult.Invalid(listOf(NewCardProblem.BLANK_ANSWER)), result)
        assertEquals(emptyList(), wheel.cards())
    }

    @Test
    fun wrongGradeIsCorrectedFromTheDateOfThatReview() = runWheelTest { wheel ->
        val card = addAndWaitUntilDue(wheel)
        wheel.review(card.id, Recall.REMEMBERED)
        val reviewedAt = clock.now()
        clock.advanceBy(2.hours)

        val corrected = assertIs<CorrectReviewResult.Corrected>(wheel.correctLastReview(card.id, Recall.FORGOT)).card

        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 1.days, ladderStep = 0), corrected.schedule)
        assertEquals(corrected, wheel.find(card.id))
    }

    @Test
    fun cardWithoutReviewsHasNothingToCorrect() = runWheelTest { wheel ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card

        assertEquals(CorrectReviewResult.NoReview, wheel.correctLastReview(card.id, Recall.FORGOT))
    }

    @Test
    fun learnedCardCanBeBroughtBack() = runWheelTest { wheel ->
        val card = addAndWaitUntilDue(wheel)
        repeat(6) {
            wheel.review(card.id, Recall.REMEMBERED)
            clock.advanceBy(60.days)
        }
        assertIs<CardSchedule.Learned>(wheel.find(card.id)?.schedule)

        val back = assertIs<BringBackCardResult.BroughtBack>(wheel.bringBack(card.id)).card

        assertEquals(CardSchedule.Active(nextReviewAt = clock.now(), ladderStep = 0), back.schedule)
        assertEquals(card.id, wheel.next()?.id)
        assertIs<BringBackCardResult.AlreadyOnWheel>(wheel.bringBack(card.id))
    }

    @Test
    fun unknownCardIsReportedAsNotFound() = runWheelTest { wheel ->
        assertEquals(ReviewResult.CardNotFound, wheel.review("missing", Recall.REMEMBERED))
        assertEquals(CorrectReviewResult.CardNotFound, wheel.correctLastReview("missing", Recall.FORGOT))
        assertEquals(BringBackCardResult.CardNotFound, wheel.bringBack("missing"))
        assertNull(wheel.find("missing"))
    }

    @Test
    fun anotherWheelOnTheSameDatabaseSeesTheSameCards() = runWheelTest { wheel ->
        // The desktop app and the MCP server open the same file, each with its own wheel.
        val card = addAndWaitUntilDue(wheel)
        val other = newWheel(StandardTestDispatcher(testScheduler))

        other.review(card.id, Recall.REMEMBERED)

        assertEquals(1, wheel.find(card.id)?.reviews?.size)
    }

    @Test
    fun timesAreKeptToTheMillisecondLikeTheDatabase() = runWheelTest { wheel ->
        clock.current = DAY_ONE + 1.milliseconds + 999.nanoseconds

        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card

        assertEquals(DAY_ONE + 1.milliseconds, card.createdAt)
        assertEquals(card, wheel.find(card.id))
    }

    @Test
    fun defaultIdsAreRandomUuids() = runTest {
        val wheel = newWheel(StandardTestDispatcher(testScheduler))

        val first = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        val second = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card

        assertNotEquals(first.id, second.id)
        assertEquals(36, first.id.length)
    }

    private suspend fun addAndWaitUntilDue(wheel: RevisionWheel) =
        assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card.also { clock.advanceBy(1.days) }

    private fun newWheel(dispatcher: CoroutineDispatcher, newId: (() -> String)? = null): RevisionWheel {
        val database = WheelDatabase(driver)
        val cards = CardRepository(database, dispatcher)
        val settings = SettingRepository(database, dispatcher)
        return if (newId == null) {
            RevisionWheel(cards, settings, clock)
        } else {
            RevisionWheel(cards, settings, clock, newId = newId)
        }
    }

    @Test
    fun sampleCardsAreSavedWithOneDueNowWhateverTheJoinDelay() = runWheelTest { wheel ->
        wheel.setJoinDelay(7.days)

        val samples = wheel.addSampleCards()

        assertEquals(3, samples.size)
        assertEquals(SAMPLE_CARDS.map { it.card.question }, samples.map { it.question })
        assertEquals(listOf(DAY_ONE, DAY_ONE + 1.days, DAY_ONE + 3.days), samples.map { it.joinsWheelAt })
        assertEquals(listOf(samples.first().id), wheel.due().map { it.id })
        assertEquals(samples.map { it.id }.toSet(), wheel.cards().map { it.id }.toSet())
    }

    @Test
    fun everySampleCardIsValid() {
        SAMPLE_CARDS.forEach { assertEquals(emptyList(), it.card.problems()) }
    }

    private fun runWheelTest(block: suspend TestScope.(RevisionWheel) -> Unit) = runTest {
        block(newWheel(StandardTestDispatcher(testScheduler), newId = { "card-${++lastId}" }))
    }
}
