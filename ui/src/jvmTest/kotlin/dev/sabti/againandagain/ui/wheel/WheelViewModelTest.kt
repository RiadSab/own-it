package dev.sabti.againandagain.ui.wheel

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
    fun oneWheelReachesEveryCardNewestToOldestAndStartsOnTheNextDueCard() = runTest(dispatcher) {
        val ids = (1..40).map {
            val id = testWheel.add("Card $it")
            testWheel.advanceBy(1.days)
            id
        }
        val model = loadedViewModel()
        assertEquals(ids.first(), model.uiState.value.selectedCard?.card?.cardId)
        model.onUiEvent(WheelUiEvent.Select(0))
        assertEquals(ids.last(), model.uiState.value.selectedCard?.card?.cardId)
        model.onUiEvent(WheelUiEvent.Select(1000))
        assertEquals(39, model.uiState.value.selectedIndex)
        assertEquals(ids.first(), model.uiState.value.selectedCard?.card?.cardId)
        assertTrue(model.uiState.value.slots.size <= 15)
        model.onUiEvent(WheelUiEvent.Select(-5))
        assertEquals(0, model.uiState.value.selectedIndex)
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
        model.onUiEvent(WheelUiEvent.Scrolled(1))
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
        model.onUiEvent(WheelUiEvent.Answer(true, first))
        model.onUiEvent(WheelUiEvent.Answer(true, first))
        advanceUntilIdle()
        assertEquals(1, testWheel.wheel.find(first)?.reviews?.size)
        assertEquals(0, testWheel.wheel.find(second)?.reviews?.size)
        assertEquals(second, model.uiState.value.selectedCard?.card?.cardId)
        model.onUiEvent(WheelUiEvent.ShowAnswer(first))
        assertFalse(model.uiState.value.selectedCard?.card?.isAnswerShown ?: true)
    }

    @Test
    fun theLastReviewKeepsTheCardVisibleWithItsNewSchedule() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        testWheel.advanceBy(1.days)
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.ShowAnswer(id))
        model.onUiEvent(WheelUiEvent.Answer(false, id))
        advanceUntilIdle()
        assertEquals(id, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals("next review tomorrow", model.uiState.value.selectedCard?.status)
        assertFalse(model.uiState.value.selectedCard?.canReview ?: true)
        assertEquals(0, model.uiState.value.dueCount)
    }

    @Test
    fun selectionSurvivesSyncInsertionAndMovesToANeighborAfterDeletion() = runTest(dispatcher) {
        val old = testWheel.add("Old")
        testWheel.advanceBy(1.days)
        val selected = testWheel.add("Selected")
        val model = loadedViewModel()
        model.onUiEvent(WheelUiEvent.Select(0))
        testWheel.advanceBy(1.days)
        testWheel.add("New arrival")
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertEquals(selected, model.uiState.value.selectedCard?.card?.cardId)
        assertEquals(1, model.uiState.value.selectedIndex)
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
        assertEquals(0, model.uiState.value.selectedIndex)
        model.onUiEvent(WheelUiEvent.NextDue)
        assertTrue(model.uiState.value.selectedCard?.canReview == true)
    }

    @Test
    fun waitingCardsBecomeReviewableOnRefreshAndADeletedSelectionDisappears() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        val model = loadedViewModel()
        assertFalse(model.uiState.value.selectedCard?.canReview ?: true)
        testWheel.advanceBy(1.days)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertTrue(model.uiState.value.selectedCard?.canReview == true)
        testWheel.wheel.delete(id)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertNull(model.uiState.value.selectedCard)
        assertEquals(emptyList(), model.uiState.value.slots)
    }

    private fun TestScope.loadedViewModel(): WheelViewModel {
        val model = WheelViewModel(testWheel.wheel, { Duration.ZERO }, refreshSignals)
        advanceUntilIdle()
        return model
    }
}
