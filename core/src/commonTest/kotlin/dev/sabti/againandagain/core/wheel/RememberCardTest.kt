package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.sampleNewCard
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.days

class RememberCardTest {
    private val driver = createTestSqlDriver()
    private val clock = TestClock(DAY_ONE)
    private var lastId = 0

    @AfterTest
    fun closeDriver() = driver.close()

    @Test
    fun threeIdenticalCallsReturnOneCardWithoutChangingItsReviewOrSyncSequence() = runRememberTest {
            wheel,
            repository,
        ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        clock.advanceBy(1.days)
        wheel.review(first.id, Recall.REMEMBERED)
        val reviewed = wheel.find(first.id)
        val changes = repository.changesSince()

        repeat(3) {
            val duplicate = assertIs<RememberCardResult.AlreadySaved>(wheel.remember(sampleNewCard())).card
            assertEquals(reviewed, duplicate)
        }
        assertEquals(listOf(reviewed), wheel.cards())
        assertEquals(changes, repository.changesSince())
        assertEquals(changes.through, repository.changes.value)
    }

    @Test
    fun rewordedQuestionsOnTheSameTopicMustBeComparedBeforeSaving() = runRememberTest { wheel, repository ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        val before = repository.changesSince()
        for (question in listOf("How does REQUIRES_NEW behave?", "What happens to the outer transaction?")) {
            val result = assertIs<RememberCardResult.NeedsComparison>(
                wheel.remember(sampleNewCard(topic = "  SPRING\n transactions  ", question = question)),
            )
            assertEquals(listOf(first), result.cards)
        }
        assertEquals(listOf(first), wheel.cards())
        assertEquals(before, repository.changesSince())
    }

    @Test
    fun aDistinctConceptCanBeSavedAfterComparingAllRelatedCardsAndRetriedSafely() = runRememberTest { wheel, _ ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        val distinct =
            sampleNewCard(question = "When does a transaction roll back?", answer = "On an unchecked exception.")
        val second = assertIs<RememberCardResult.Added>(wheel.remember(distinct, setOf(first.id))).card
        assertIs<RememberCardResult.AlreadySaved>(wheel.remember(distinct, setOf(first.id, second.id)))
        assertEquals(2, wheel.cards().size)
    }

    @Test
    fun anUnknownOrOutdatedComparisonListCannotSkipNewRelatedCards() = runRememberTest { wheel, _ ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        val second = assertIs<RememberCardResult.Added>(
            wheel.remember(sampleNewCard(question = "Second concept?"), setOf(first.id)),
        ).card
        val result = assertIs<RememberCardResult.NeedsComparison>(
            wheel.remember(sampleNewCard(question = "Third concept?"), setOf(first.id, "missing")),
        )
        assertEquals(listOf(second), result.cards)
        assertEquals(2, wheel.cards().size)
    }

    @Test
    fun changingSourceReusesTheCardAndChangingTopicRequiresComparison() = runRememberTest { wheel, _ ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        val repeat = sampleNewCard(source = CardSource.Link("https://example.com"))
        assertEquals(first, assertIs<RememberCardResult.AlreadySaved>(wheel.remember(repeat)).card)
        assertEquals(
            listOf(first),
            assertIs<RememberCardResult.NeedsComparison>(
                wheel.remember(repeat.copy(topic = "Transaction propagation")),
            ).cards,
        )
        assertEquals(listOf(first), wheel.cards())
    }

    @Test
    fun aChangedAnswerForTheSameQuestionNeedsComparisonAndDoesNotOverwrite() = runRememberTest { wheel, _ ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        val result = assertIs<RememberCardResult.NeedsComparison>(
            wheel.remember(sampleNewCard(topic = "Another label", answer = "A corrected answer.")),
        )
        assertEquals(listOf(first), result.cards)
        assertEquals(first, wheel.find(first.id))
    }

    @Test
    fun learnedCardsAreStillCheckedWithoutBeingReactivated() = runRememberTest { wheel, _ ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        repeat(6) { wheel.review(first.id, Recall.REMEMBERED) }
        val learned = wheel.find(first.id)
        assertEquals(learned, assertIs<RememberCardResult.AlreadySaved>(wheel.remember(sampleNewCard())).card)
        assertEquals(listOf(learned), wheel.cards())
    }

    @Test
    fun anUnrelatedQuestionSavesNormally() = runRememberTest { wheel, _ ->
        wheel.remember(sampleNewCard())
        assertIs<RememberCardResult.Added>(
            wheel.remember(NewCard("SQL", "What is an index?", "A lookup structure.")),
        )
        assertEquals(2, wheel.cards().size)
    }

    @Test
    fun deletingACardAllowsANewCopyWithAFreshIdWithoutRemovingTheDeletionMark() = runRememberTest { wheel, repository ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        wheel.delete(first.id)
        val replacement = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        assertNotEquals(first.id, replacement.id)
        assertEquals(listOf(replacement), wheel.cards())
        assertEquals(first.id, repository.changesSince().changes.deletions.single().id)
    }

    @Test
    fun existingDuplicatesReuseTheOldestCardWithoutDeletingAnyHistory() = runRememberTest { wheel, _ ->
        val first = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        clock.advanceBy(1.days)
        wheel.add(sampleNewCard())
        assertEquals(first, assertIs<RememberCardResult.AlreadySaved>(wheel.remember(sampleNewCard())).card)
        assertEquals(2, wheel.cards().size)
    }

    @Test
    fun aReusedIdCannotOverwriteOrResurrectACard() = runRememberTest { wheel, repository ->
        val first = assertIs<RememberCardResult.Added>(wheel.remember(sampleNewCard())).card
        val different = first.copy(topic = "SQL", question = "What is an index?", answer = "A lookup structure.")
        assertIs<RememberCardResult.IdConflict>(repository.remember(different, emptySet()))
        assertEquals(first, wheel.find(first.id))
        wheel.delete(first.id)
        assertIs<RememberCardResult.IdConflict>(repository.remember(different, emptySet()))
        assertEquals(emptyList(), wheel.cards())
    }

    private fun runRememberTest(block: suspend TestScope.(RevisionWheel, CardRepository) -> Unit) = runTest {
        val database = WheelDatabase(driver)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = CardRepository(database, dispatcher)
        val wheel =
            RevisionWheel(repository, SettingRepository(database, dispatcher), clock, newId = { "card-${++lastId}" })
        block(wheel, repository)
    }
}
