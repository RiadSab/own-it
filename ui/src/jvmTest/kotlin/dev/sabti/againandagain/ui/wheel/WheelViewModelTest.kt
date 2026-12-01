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
    fun aReviewedCardDeletedBySyncLeavesNoStaleSlot() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        testWheel.advanceBy(1.days)
        val viewModel = loadedViewModel()
        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = true))
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.slots.size)
        testWheel.wheel.delete(id)
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertEquals(emptyList(), viewModel.uiState.value.slots)
        assertEquals(0, viewModel.uiState.value.cardCount)
    }

    @Test
    fun dueCardsComeFirstWithTheOldestUnderThePointer() = runTest(dispatcher) {
        val first = testWheel.add("Spring transactions")
        val second = testWheel.add("SQL indexes")
        testWheel.advanceBy(1.days)
        val waiting = testWheel.add("Kotlin coroutines")

        val state = loadedViewModel().uiState.value

        assertEquals(listOf(first, second, waiting), state.slots.map { it.cardId })
        assertEquals(listOf(0, 1, 2), state.slots.map { it.position })
        assertEquals(listOf(SlotKind.CURRENT, SlotKind.DUE, SlotKind.UPCOMING), state.slots.map { it.kind })
        assertEquals(listOf("due now", "due now", "joins tomorrow"), state.slots.map { it.label })
        assertEquals(2, state.dueCount)
        assertEquals(first, state.review?.cardId)
        assertFalse(state.review?.isAnswerShown ?: true)
        assertEquals(3, state.cardCount)
    }

    @Test
    fun reviewedCardMovesAboveThePointerAndTheNextOneTakesItsPlace() = runTest(dispatcher) {
        val first = testWheel.add("Spring transactions")
        val second = testWheel.add("SQL indexes")
        testWheel.advanceBy(1.days)
        val viewModel = loadedViewModel()

        viewModel.onUiEvent(WheelUiEvent.ShowAnswer())
        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = true))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        val reviewed = state.slots.single { it.position == -1 }
        assertEquals(first, reviewed.cardId)
        assertEquals(first, reviewed.key, "the reviewed card keeps its key, so it glides up instead of jumping")
        assertEquals(SlotKind.REMEMBERED, reviewed.kind)
        assertEquals(second, state.review?.cardId)
        assertFalse(state.review?.isAnswerShown ?: true)
        // The reviewed card shows only once, above the pointer, even though its next review is in the queue's range.
        assertEquals(listOf(-1, 0), state.slots.map { it.position })
        assertEquals(1, state.dueCount)
    }

    @Test
    fun withTheOnlyCardReviewedThePanelStillGivesItsNextReview() = runTest(dispatcher) {
        testWheel.add("Spring transactions")
        testWheel.advanceBy(1.days)
        val viewModel = loadedViewModel()

        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = true))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(-1), state.slots.map { it.position })
        assertNull(state.review)
        assertEquals("in 3 days", state.nextReviewLabel)
    }

    @Test
    fun aDoubleTapReviewsTheCardOnlyOnce() = runTest(dispatcher) {
        val first = testWheel.add("Spring transactions")
        val second = testWheel.add("SQL indexes")
        testWheel.advanceBy(1.days)
        val viewModel = loadedViewModel()

        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = true))
        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = true))
        advanceUntilIdle()

        assertEquals(1, testWheel.wheel.find(first)?.reviews?.size)
        assertEquals(0, testWheel.wheel.find(second)?.reviews?.size)
        assertEquals(second, viewModel.uiState.value.review?.cardId)
    }

    @Test
    fun forgottenCardIsMarkedSoAboveThePointer() = runTest(dispatcher) {
        testWheel.add("Spring transactions")
        testWheel.advanceBy(1.days)
        val viewModel = loadedViewModel()

        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = false))
        advanceUntilIdle()

        val reviewed = viewModel.uiState.value.slots.single { it.position == -1 }
        assertEquals(SlotKind.FORGOT, reviewed.kind)
        assertEquals("forgot", reviewed.label)
        assertEquals("tomorrow", viewModel.uiState.value.nextReviewLabel)
    }

    @Test
    fun revealedAnswerStaysRevealedWhenTheWheelReloads() = runTest(dispatcher) {
        testWheel.add("Spring transactions")
        testWheel.advanceBy(1.days)
        val viewModel = loadedViewModel()

        viewModel.onUiEvent(WheelUiEvent.ShowAnswer())
        refreshSignals.emit(Unit)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.review?.isAnswerShown ?: false)
    }

    @Test
    fun cardSavedByAnotherProcessAppearsOnTheWheel() = runTest(dispatcher) {
        val viewModel = loadedViewModel()
        assertEquals(emptyList(), viewModel.uiState.value.slots)

        // The MCP server saves a card from a chat, and the database watcher sends a signal.
        testWheel.add("Spring transactions")
        refreshSignals.emit(Unit)
        advanceUntilIdle()

        val slot = viewModel.uiState.value.slots.single()
        assertEquals("Spring transactions", slot.topic)
        assertEquals("joins tomorrow", slot.label)
        assertEquals(SlotKind.UPCOMING, slot.kind)
        assertNull(viewModel.uiState.value.review)
        assertEquals("tomorrow", viewModel.uiState.value.nextReviewLabel)
    }

    @Test
    fun cardBecomesDueAsTimePasses() = runTest(dispatcher) {
        testWheel.add("Spring transactions")
        val viewModel = loadedViewModel()
        assertNull(viewModel.uiState.value.review)

        testWheel.advanceBy(1.days)
        refreshSignals.emit(Unit)
        advanceUntilIdle()

        assertEquals("Spring transactions", viewModel.uiState.value.review?.topic)
    }

    @Test
    fun emptyWheelHasNoNextReview() = runTest(dispatcher) {
        val state = loadedViewModel().uiState.value

        assertFalse(state.isLoading)
        assertNull(state.nextReviewLabel)
        assertEquals(0, state.cardCount)
    }

    @Test
    fun browsingReachesTheOldestCardBeyondTheVisibleSlots() = runTest(dispatcher) {
        val ids = (1..40).map {
            val id = testWheel.add("Card $it")
            testWheel.advanceBy(1.days)
            id
        }
        val viewModel = loadedViewModel()
        viewModel.onUiEvent(WheelUiEvent.ChangeMode(WheelMode.BROWSE))
        assertEquals(ids.last(), viewModel.uiState.value.browsedCard?.card?.cardId)

        viewModel.onUiEvent(WheelUiEvent.BrowseTo(39))

        val state = viewModel.uiState.value
        assertEquals(ids.first(), state.browsedCard?.card?.cardId)
        assertEquals(39, state.browseIndex)
        assertEquals("2026-12-01", state.browsedCard?.savedDate)
        assertEquals(ids.first(), state.slots.single { it.position == 0 }.cardId)
        assertTrue(state.slots.size <= 15)
        viewModel.onUiEvent(WheelUiEvent.BrowseTo(1000))
        assertEquals(39, viewModel.uiState.value.browseIndex)
        viewModel.onUiEvent(WheelUiEvent.BrowseTo(-10))
        assertEquals(0, viewModel.uiState.value.browseIndex)
    }

    @Test
    fun browsingLearnedCardsNeverRecordsAReviewOrChangesASchedule() = runTest(dispatcher) {
        val learned = testWheel.add("Learned SQL")
        repeat(6) {
            testWheel.advanceBy(1.days)
            testWheel.wheel.review(learned, Recall.REMEMBERED)
        }
        testWheel.add("New Kotlin")
        val before = testWheel.wheel.cards()
        val viewModel = loadedViewModel()
        viewModel.onUiEvent(WheelUiEvent.ChangeMode(WheelMode.BROWSE))
        viewModel.onUiEvent(WheelUiEvent.BrowseScrolled(1))
        viewModel.onUiEvent(WheelUiEvent.ShowAnswer())
        assertEquals("learned", viewModel.uiState.value.browsedCard?.status)
        assertTrue(viewModel.uiState.value.browsedCard?.card?.isAnswerShown == true)
        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = false))
        advanceUntilIdle()

        assertEquals(before, testWheel.wheel.cards())
        viewModel.onUiEvent(WheelUiEvent.BrowseTo(0))
        assertFalse(viewModel.uiState.value.browsedCard?.card?.isAnswerShown ?: true)
    }

    @Test
    fun browsingPreservesTheSelectedCardAcrossInsertionsAndHandlesItsDeletion() = runTest(dispatcher) {
        val oldest = testWheel.add("Oldest")
        testWheel.advanceBy(1.days)
        val selected = testWheel.add("Selected")
        testWheel.advanceBy(1.days)
        testWheel.add("Newest")
        val viewModel = loadedViewModel()
        viewModel.onUiEvent(WheelUiEvent.ChangeMode(WheelMode.BROWSE))
        viewModel.onUiEvent(WheelUiEvent.BrowseTo(1))
        viewModel.onUiEvent(WheelUiEvent.ShowAnswer())
        testWheel.advanceBy(1.days)
        testWheel.add("Arrived from sync")
        refreshSignals.emit(Unit)
        advanceUntilIdle()

        assertEquals(selected, viewModel.uiState.value.browsedCard?.card?.cardId)
        assertEquals(2, viewModel.uiState.value.browseIndex)
        assertEquals(2, viewModel.uiState.value.browseScrollRequest.index)
        assertTrue(viewModel.uiState.value.browsedCard?.card?.isAnswerShown == true)
        testWheel.wheel.delete(selected)
        refreshSignals.emit(Unit)
        advanceUntilIdle()

        assertEquals(oldest, viewModel.uiState.value.browsedCard?.card?.cardId)
        assertFalse(viewModel.uiState.value.browsedCard?.card?.isAnswerShown ?: true)
    }

    @Test
    fun switchingToBrowseCancelsAQueuedReviewAndReturningKeepsTheDueOrder() = runTest(dispatcher) {
        val first = testWheel.add("First due")
        testWheel.advanceBy(1.days)
        testWheel.add("New card")
        val viewModel = loadedViewModel()
        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = true))
        viewModel.onUiEvent(WheelUiEvent.ChangeMode(WheelMode.BROWSE))
        advanceUntilIdle()
        assertEquals(0, testWheel.wheel.find(first)?.reviews?.size)

        viewModel.onUiEvent(WheelUiEvent.ChangeMode(WheelMode.REVIEW))

        assertEquals(first, viewModel.uiState.value.review?.cardId)
        assertEquals(first, viewModel.uiState.value.slots.single { it.position == 0 }.cardId)
    }

    @Test
    fun anEmptyCollectionCanBeBrowsedAndRefilled() = runTest(dispatcher) {
        val viewModel = loadedViewModel()
        viewModel.onUiEvent(WheelUiEvent.ChangeMode(WheelMode.BROWSE))
        viewModel.onUiEvent(WheelUiEvent.BrowseTo(5))
        assertNull(viewModel.uiState.value.browsedCard)
        assertEquals(emptyList(), viewModel.uiState.value.slots)
        val id = testWheel.add("First saved card")
        refreshSignals.emit(Unit)
        advanceUntilIdle()
        assertEquals(id, viewModel.uiState.value.browsedCard?.card?.cardId)
        assertEquals(0, viewModel.uiState.value.browseIndex)
    }

    @Test
    fun actionsFromAnOutgoingCardCannotRevealOrGradeTheNextCard() = runTest(dispatcher) {
        val first = testWheel.add("First due")
        val second = testWheel.add("Second due")
        testWheel.advanceBy(1.days)
        val viewModel = loadedViewModel()
        viewModel.onUiEvent(WheelUiEvent.ShowAnswer(first, WheelMode.REVIEW))
        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = true, cardId = first))
        advanceUntilIdle()
        assertEquals(second, viewModel.uiState.value.review?.cardId)

        viewModel.onUiEvent(WheelUiEvent.ShowAnswer(first, WheelMode.REVIEW))
        viewModel.onUiEvent(WheelUiEvent.Answer(remembered = false, cardId = first))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.review?.isAnswerShown ?: true)
        assertEquals(0, testWheel.wheel.find(second)?.reviews?.size)
        viewModel.onUiEvent(WheelUiEvent.ChangeMode(WheelMode.BROWSE))
        viewModel.onUiEvent(WheelUiEvent.ShowAnswer(first, WheelMode.REVIEW))
        assertFalse(viewModel.uiState.value.browsedCard?.card?.isAnswerShown ?: true)
    }

    private fun TestScope.loadedViewModel(): WheelViewModel {
        val viewModel = WheelViewModel(testWheel.wheel, utcOffset = { Duration.ZERO }, refreshSignals = refreshSignals)
        advanceUntilIdle()
        return viewModel
    }
}
