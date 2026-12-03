package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.sampleNewCard
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class ReviewUndoTest {
    private val driver = createTestSqlDriver()
    private val clock = TestClock(DAY_ONE)

    @AfterTest
    fun close() = driver.close()

    @Test
    fun undoRestoresTheExactPreviousHistoryAndScheduleForEveryOutcome() = checkUndo { wheel, repository ->
        for (recall in Recall.entries) {
            val link = CardSource.Link("https://example.org/indexes")
            val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard(source = link))).card
            clock.advanceBy(1.days)
            val receipt = assertIs<ReviewDueResult.Reviewed>(wheel.reviewDue(card.id, recall, link.url)).undo
            assertIs<ReviewDueResult.NotDue>(wheel.reviewDue(card.id, recall))
            val cursor = repository.changesSince().through
            val restored = assertIs<UndoReviewResult.Undone>(wheel.undoReview(receipt)).card
            assertEquals(card.schedule, restored.schedule)
            assertEquals(card.reviews, restored.reviews)
            assertEquals(card.joinsWheelAt, restored.joinsWheelAt)
            assertTrue(restored.scheduleChangedAt > receipt.reviewed.scheduleChangedAt)
            assertEquals(listOf(restored), repository.changesSince(cursor).changes.cards)
            assertIs<UndoReviewResult.Changed>(wheel.undoReview(receipt))
        }
    }

    @Test
    fun changingTheReadingBeforeCompletingItLeavesTheScheduleAndHistoryAlone() = checkUndo { wheel, _ ->
        val link = CardSource.Link("https://example.org/indexes")
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard(source = link))).card
        clock.advanceBy(1.days)
        val edited = assertIs<EditCardResult.Edited>(wheel.edit(card.id, sampleNewCard())).card
        assertIs<ReviewDueResult.SourceChanged>(wheel.reviewDue(card.id, Recall.REVISED, link.url))
        assertEquals(edited, wheel.find(card.id))
    }

    @Test
    fun undoPreservesLaterTextEdits() = checkUndo { wheel, _ ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        clock.advanceBy(1.days)
        val receipt = assertIs<ReviewDueResult.Reviewed>(wheel.reviewDue(card.id, Recall.REMEMBERED)).undo
        val edited = assertIs<EditCardResult.Edited>(wheel.edit(card.id, sampleNewCard(answer = "Updated answer"))).card
        val restored = assertIs<UndoReviewResult.Undone>(wheel.undoReview(receipt)).card
        assertEquals(edited.answer, restored.answer)
        assertEquals(edited.textsChangedAt, restored.textsChangedAt)
        assertEquals(card.reviews, restored.reviews)
    }

    @Test
    fun undoCannotReplaceALaterCorrectionOrResurrectADeletion() = checkUndo { wheel, repository ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        clock.advanceBy(1.days)
        val receipt = assertIs<ReviewDueResult.Reviewed>(wheel.reviewDue(card.id, Recall.REMEMBERED)).undo
        wheel.correctLastReview(card.id, Recall.FORGOT)
        val changes = repository.changesSince()
        assertIs<UndoReviewResult.Changed>(wheel.undoReview(receipt))
        assertEquals(changes, repository.changesSince())
        wheel.delete(card.id)
        assertIs<UndoReviewResult.CardNotFound>(wheel.undoReview(receipt))
        assertEquals(emptyList(), wheel.cards())
    }

    @Test
    fun undoCannotReplaceASyncedSchedule() = checkUndo { wheel, repository ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        clock.advanceBy(1.days)
        val receipt = assertIs<ReviewDueResult.Reviewed>(wheel.reviewDue(card.id, Recall.REMEMBERED)).undo
        val remote = receipt.reviewed.copy(scheduleChangedAt = clock.now() + 1.days)
        repository.exchange(dev.sabti.againandagain.core.sync.CardChanges(cards = listOf(remote)))
        assertIs<UndoReviewResult.Changed>(wheel.undoReview(receipt))
        assertEquals(remote, wheel.find(card.id))
    }

    @Test
    fun onlyDueExistingCardsCanBeReviewedWithUndo() = checkUndo { wheel, _ ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        assertIs<ReviewDueResult.NotDue>(wheel.reviewDue(card.id, Recall.REMEMBERED))
        assertIs<ReviewDueResult.CardNotFound>(wheel.reviewDue("missing", Recall.REMEMBERED))
        assertEquals(card, wheel.find(card.id))
    }

    @Test
    fun undoOfTheFinalLearningReviewRestoresEarlierReviewsAndTheDueSchedule() = checkUndo { wheel, _ ->
        val card = assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card
        repeat(5) { wheel.review(card.id, Recall.REMEMBERED) }
        clock.advanceBy(60.days)
        val before = requireNotNull(wheel.find(card.id))
        val receipt = assertIs<ReviewDueResult.Reviewed>(wheel.reviewDue(card.id, Recall.REMEMBERED)).undo
        assertIs<dev.sabti.againandagain.core.card.CardSchedule.Learned>(receipt.reviewed.schedule)
        val restored = assertIs<UndoReviewResult.Undone>(wheel.undoReview(receipt)).card
        assertEquals(before.reviews, restored.reviews)
        assertEquals(before.schedule, restored.schedule)
        assertEquals(CardStatus.DUE, restored.statusAt(clock.now()))
    }

    private fun checkUndo(block: suspend (RevisionWheel, CardRepository) -> Unit) = runTest {
        val database = WheelDatabase(driver)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repository = CardRepository(database, dispatcher)
        block(RevisionWheel(repository, SettingRepository(database, dispatcher), clock), repository)
    }
}
