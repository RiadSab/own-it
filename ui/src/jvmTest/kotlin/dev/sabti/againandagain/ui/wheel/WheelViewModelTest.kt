package dev.sabti.againandagain.ui.wheel

import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.ui.TestWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class WheelViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val testWheel = TestWheel(dispatcher)
    private val refreshSignals = MutableSharedFlow<Unit>()

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        testWheel.close()
    }

    @Test
    fun dueCardsComeFirstInReviewOrderAheadOfNewerSavedCards() = runTest(dispatcher) {
        val first = testWheel.add("First due")
        testWheel.advanceBy(1.days)
        val second = testWheel.add("Second due")
        testWheel.advanceBy(1.days)
        val newest = testWheel.add("Not due yet")
        val model = loadedViewModel()
        assertEquals(first, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals(listOf(first, second, newest), model.uiState.value.slots.map { it.cardId })
        assertEquals(0, model.uiState.value.selectedIndex)
        model.onUiEvent(WheelUiEvent.Select(2))
        assertEquals(newest, model.uiState.value.selectedCard?.card?.cardId)
        model.onUiEvent(WheelUiEvent.Select(0))
        assertEquals(first, model.uiState.value.selectedCard?.card?.cardId)
    }

    @Test
    fun onlyTheDueReadingOpenedOnThisCardCanBeCompletedOnce() = runTest(dispatcher) {
        val link = CardSource.Link("https://example.org/sql")
        val first = testWheel.add("SQL", source = link)
        val second = testWheel.add("Java", source = link)
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.MarkRevised(first, link.url))
        advanceUntilIdle()
        assertEquals(0, testWheel.wheel.find(first)?.reviews?.size)
        model.onUiEvent(WheelUiEvent.ReadingOpened(first, link.url))
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertTrue(model.uiState.value.selectedCard?.card?.readingOpened == true)
        model.onUiEvent(WheelUiEvent.MarkRevised(first, "https://example.org/other"))
        model.onUiEvent(WheelUiEvent.MarkRevised(second, link.url))
        advanceUntilIdle()
        assertEquals(0, testWheel.wheel.find(first)?.reviews?.size)
        assertEquals(0, testWheel.wheel.find(second)?.reviews?.size)
        model.onUiEvent(WheelUiEvent.MarkRevised(first, link.url))
        model.onUiEvent(WheelUiEvent.MarkRevised(first, link.url))
        advanceUntilIdle()
        assertEquals(Recall.REVISED, testWheel.wheel.find(first)?.reviews?.single()?.recall)
        assertEquals(second, model.uiState.value.selectedCard?.card?.cardId)
        assertFalse(model.uiState.value.selectedCard?.card?.readingOpened == true)
        model.onUiEvent(WheelUiEvent.Select(1))
        model.onUiEvent(WheelUiEvent.ReadingOpened(first, link.url))
        model.onUiEvent(WheelUiEvent.MarkRevised(first, link.url))
        advanceUntilIdle()
        assertEquals(1, testWheel.wheel.find(first)?.reviews?.size)
    }

    @Test
    fun aRestPositionPrecedesEverySavedCardNewestToOldestWhenNothingIsDue() = runTest(dispatcher) {
        val ids = (1..40).map {
            val id = testWheel.add("Card $it")
            // A distinct creation time without making any of these cards due.
            testWheel.advanceBy(1.minutes)
            id
        }
        val model = loadedViewModel()
        assertNull(model.uiState.value.selectedCard)
        assertEquals(40, model.uiState.value.cardCount)
        assertEquals(41, model.uiState.value.positionCount)
        assertEquals(1, model.uiState.value.slots.first().position)
        model.onUiEvent(WheelUiEvent.Select(1))
        assertEquals(ids.last(), model.uiState.value.selectedCard?.card?.cardId)
        model.onUiEvent(WheelUiEvent.Select(1000))
        assertEquals(40, model.uiState.value.selectedIndex)
        assertEquals(ids.first(), model.uiState.value.selectedCard?.card?.cardId)
        assertTrue(model.uiState.value.slots.size <= 15)
        model.onUiEvent(WheelUiEvent.Select(-5))
        assertEquals(0, model.uiState.value.selectedIndex)
        assertNull(model.uiState.value.selectedCard)
    }

    @Test
    fun draggingAndReadingLearnedCardsLeavesAllSchedulesIntact() = runTest(dispatcher) {
        val learned = testWheel.add("Learned SQL")
        repeat(6) {
            testWheel.advanceBy(1.days)
            testWheel.wheel.review(learned, Recall.REMEMBERED)
        }
        testWheel.add("New Kotlin")
        val before = testWheel.wheel.cards()
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.Scrolled(2))
        model.onUiEvent(WheelUiEvent.ShowAnswer(learned))
        model.onUiEvent(WheelUiEvent.Answer(false, learned))
        advanceUntilIdle()
        assertEquals("learned", model.uiState.value.selectedCard?.status)
        assertFalse(model.uiState.value.selectedCard?.canReview ?: true)
        assertEquals(before, testWheel.wheel.cards())
    }

    @Test
    fun reviewRequiresRevealingTheSelectedDueCardAndDoubleTapDoesNotGradeTheNext() = runTest(dispatcher) {
        val first = testWheel.add("First due")
        val second = testWheel.add("Second due")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.Answer(true, first))
        advanceUntilIdle()
        assertEquals(0, testWheel.wheel.find(first)?.reviews?.size)
        model.onUiEvent(WheelUiEvent.ShowAnswer(first))
        assertEquals(2, model.uiState.value.dueCount)
        assertEquals(0, testWheel.wheel.find(first)?.reviews?.size)
        model.onUiEvent(WheelUiEvent.Answer(true, first))
        model.onUiEvent(WheelUiEvent.Answer(true, first))
        advanceUntilIdle()
        assertEquals(1, testWheel.wheel.find(first)?.reviews?.size)
        assertEquals(0, testWheel.wheel.find(second)?.reviews?.size)
        assertEquals(second, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals(listOf(second, first), model.uiState.value.slots.map { it.cardId })
        model.onUiEvent(WheelUiEvent.ShowAnswer(first))
        assertFalse(model.uiState.value.selectedCard?.card?.isAnswerShown ?: true)
    }

    @Test
    fun theLastRememberedCardMovesBehindTheRestPositionAndCanBeReadAgain() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.ShowAnswer(id))
        model.onUiEvent(WheelUiEvent.Answer(true, id))
        advanceUntilIdle()
        assertNull(model.uiState.value.selectedCard)
        assertEquals("Next review in 3 days", model.uiState.value.nextReviewLabel)
        assertEquals(0, model.uiState.value.dueCount)
        assertEquals(1, model.uiState.value.cardCount)
        assertEquals(1, model.uiState.value.slots.single().position)
        model.onUiEvent(WheelUiEvent.Scrolled(1))
        assertEquals(id, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals("next review in 3 days", model.uiState.value.selectedCard?.status)
        model.onUiEvent(WheelUiEvent.ShowAnswer(id))
        model.onUiEvent(WheelUiEvent.Answer(true, id))
        advanceUntilIdle()
        assertEquals(1, testWheel.wheel.find(id)?.reviews?.size)
        assertFalse(model.uiState.value.selectedCard?.canReview ?: true)
        model.onUiEvent(WheelUiEvent.Select(0))
        assertNull(model.uiState.value.selectedCard)
    }

    @Test
    fun forgettingTheLastCardAlsoFinishesTodayAndSchedulesTomorrow() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.ShowAnswer(id))
        model.onUiEvent(WheelUiEvent.Answer(false, id))
        advanceUntilIdle()
        assertNull(model.uiState.value.selectedCard)
        assertEquals("Next review tomorrow", model.uiState.value.nextReviewLabel)
        assertEquals(1, testWheel.wheel.find(id)?.reviews?.size)
    }

    @Test
    fun restartingAfterAReviewStillStartsCaughtUp() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        testWheel.advanceBy(1.days)
        testWheel.wheel.review(id, Recall.REMEMBERED)
        val model = loadedViewModel()
        assertNull(model.uiState.value.selectedCard)
        assertEquals("Next review in 3 days", model.uiState.value.nextReviewLabel)
        assertEquals(1, model.uiState.value.slots.single().position)
    }

    @Test
    fun learnedCardsRemainReachableWithoutInventingANextReview() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        repeat(6) { testWheel.wheel.review(id, Recall.REMEMBERED) }
        val model = loadedViewModel()
        assertNull(model.uiState.value.selectedCard)
        assertNull(model.uiState.value.nextReviewLabel)
        model.onUiEvent(WheelUiEvent.Select(1))
        assertEquals(id, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals("learned", model.uiState.value.selectedCard?.status)
    }

    @Test
    fun selectionSurvivesSyncInsertionAndMovesToANeighborAfterDeletion() = runTest(dispatcher) {
        val old = testWheel.add("Old")
        testWheel.advanceBy(1.minutes)
        val selected = testWheel.add("Selected")
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.Select(1))
        testWheel.advanceBy(1.minutes)
        testWheel.add("New arrival")
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertEquals(selected, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals(2, model.uiState.value.selectedIndex)
        testWheel.wheel.delete(selected)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertEquals(old, model.uiState.value.selectedCard?.card?.cardId)
    }

    @Test
    fun savingACardSelectsItEvenWhenAnOlderCardIsDue() = runTest(dispatcher) {
        testWheel.add("Due")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        val saved = testWheel.add("Newly saved")
        model.onUiEvent(WheelUiEvent.Refresh(selectCardId = saved))
        advanceUntilIdle()
        assertEquals(saved, model.uiState.value.selectedCard?.card?.cardId)
        assertFalse(model.uiState.value.selectedCard?.canReview ?: true)
        assertEquals(1, model.uiState.value.selectedIndex)
        model.onUiEvent(WheelUiEvent.Select(0))
        assertTrue(model.uiState.value.selectedCard?.canReview == true)
    }

    @Test
    fun newDueCardsReplaceTheRestPositionAndDeletionReturnsToAnEmptyWheel() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        val model = loadedViewModel()
        assertNull(model.uiState.value.selectedCard)
        assertEquals("Next review tomorrow", model.uiState.value.nextReviewLabel)
        testWheel.advanceBy(1.days)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertTrue(model.uiState.value.selectedCard?.canReview == true)
        assertEquals(id, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals(1, model.uiState.value.positionCount)
        testWheel.wheel.delete(id)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertNull(model.uiState.value.selectedCard)
        assertEquals(0, model.uiState.value.positionCount)
        assertEquals(emptyList(), model.uiState.value.slots)
    }

    @Test
    fun aReviewOnAnotherDeviceAdvancesTheSelectedDueCard() = runTest(dispatcher) {
        val first = testWheel.add("First")
        val second = testWheel.add("Second")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        testWheel.wheel.review(first, Recall.REMEMBERED)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertEquals(second, model.uiState.value.selectedCard?.card?.cardId)
        testWheel.wheel.review(second, Recall.REMEMBERED)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertNull(model.uiState.value.selectedCard)
        assertEquals(0, model.uiState.value.dueCount)
    }

    @Test
    fun undoReturnsToTheReviewedCardWithoutKeepingTheGrade() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.ShowAnswer(id))
        model.onUiEvent(WheelUiEvent.Answer(true, id))
        advanceUntilIdle()
        val notice = requireNotNull(model.uiState.value.notice)
        assertTrue(notice.canUndo)
        model.onUiEvent(WheelUiEvent.Undo(notice.id))
        advanceUntilIdle()
        assertEquals(id, model.uiState.value.selectedCard?.card?.cardId)
        assertTrue(model.uiState.value.selectedCard?.canReview == true)
        assertEquals(0, testWheel.wheel.find(id)?.reviews?.size)
        model.onUiEvent(WheelUiEvent.Undo(notice.id))
        advanceUntilIdle()
        assertEquals(0, testWheel.wheel.find(id)?.reviews?.size)
    }

    @Test
    fun staleUndoAndDismissDoNotAffectANewerReview() = runTest(dispatcher) {
        val first = testWheel.add("First")
        val second = testWheel.add("Second")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.ShowAnswer(first))
        model.onUiEvent(WheelUiEvent.Answer(true, first))
        advanceUntilIdle()
        val old = requireNotNull(model.uiState.value.notice)
        model.onUiEvent(WheelUiEvent.ShowAnswer(second))
        model.onUiEvent(WheelUiEvent.Answer(false, second))
        advanceUntilIdle()
        val latest = model.uiState.value.notice
        model.onUiEvent(WheelUiEvent.Undo(old.id))
        model.onUiEvent(WheelUiEvent.DismissNotice(old.id))
        advanceUntilIdle()
        assertEquals(latest, model.uiState.value.notice)
        assertEquals(1, testWheel.wheel.find(first)?.reviews?.size)
        assertEquals(1, testWheel.wheel.find(second)?.reviews?.size)
    }

    @Test
    fun undoAfterExternalReviewExplainsWhyItCannotRestoreTheOldState() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.ShowAnswer(id))
        model.onUiEvent(WheelUiEvent.Answer(true, id))
        advanceUntilIdle()
        val notice = requireNotNull(model.uiState.value.notice)
        testWheel.wheel.review(id, Recall.FORGOT)
        model.onUiEvent(WheelUiEvent.Undo(notice.id))
        advanceUntilIdle()
        assertTrue(model.uiState.value.notice?.message?.startsWith("Cannot undo") == true)
        assertEquals(2, testWheel.wheel.find(id)?.reviews?.size)
    }

    @Test
    fun statusExplainsTheFirstReviewAndCompletedReview() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.Select(1))
        assertEquals("First review tomorrow", model.uiState.value.selectedCard?.reviewStatus)
        testWheel.advanceBy(1.days)
        model.onUiEvent(WheelUiEvent.Refresh())
        advanceUntilIdle()
        assertEquals("Due now", model.uiState.value.selectedCard?.reviewStatus)
        model.onUiEvent(WheelUiEvent.ShowAnswer(id))
        model.onUiEvent(WheelUiEvent.Answer(true, id))
        advanceUntilIdle()
        model.onUiEvent(WheelUiEvent.Select(1))
        assertEquals("Reviewed today · Next review in 3 days", model.uiState.value.selectedCard?.reviewStatus)
    }

    private fun TestScope.loadedViewModel(): WheelViewModel {
        val model = WheelViewModel(testWheel.wheel, { Duration.ZERO }, refreshSignals)
        advanceUntilIdle()
        return model
    }
}
