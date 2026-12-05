package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WheelScreenTest {
    private val card = ReviewCard("card-1", "SQL", "What is an index?", "A lookup structure.")
    private val state = WheelUiState(
        isLoading = false,
        cardCount = 1,
        dueCount = 1,
        slots = listOf(WheelSlot("card-1", "card-1", "SQL", "due now", 0, SlotKind.CURRENT)),
        selectedCard = SelectedCard(card, "2026-12-01", "due now", canReview = true),
    )

    @Test
    fun aSingleScreenShowsTheQuestionAndOffersAReviewAfterReveal() = runComposeUiTest {
        val events = mutableListOf<WheelUiEvent>()
        val current = mutableStateOf(state)
        setContent { screen(current.value, events) }
        onNodeWithText("Browse").assertDoesNotExist()
        onNodeWithText("Review").assertDoesNotExist()
        onNodeWithTag("question").assertIsDisplayed()
        onNodeWithText("Remembered").assertIsNotEnabled()
        onNodeWithText("Show answer").performClick()
        assertEquals(listOf<WheelUiEvent>(WheelUiEvent.ShowAnswer(card.cardId)), events)
        runOnIdle {
            current.value =
                state.copy(selectedCard = state.selectedCard?.copy(card = card.copy(isAnswerShown = true)))
        }
        onNodeWithTag("answer").assertIsDisplayed()
        onNodeWithText("Remembered").performClick()
        assertEquals(WheelUiEvent.Answer(true, card.cardId), events.last())
    }

    @Test
    fun aLearnedCardCanBeReadOnTheSamePanelWithoutGrading() = runComposeUiTest {
        setContent {
            screen(state.copy(selectedCard = SelectedCard(card.copy(isAnswerShown = true), "2026-12-01", "learned")))
        }
        onNodeWithTag("answer").assertIsDisplayed()
        onNodeWithText("Remembered").assertDoesNotExist()
        onNodeWithText("Forgot").assertDoesNotExist()
    }

    @Test
    fun anEmptyWheelHasRectangularSlotsAndTheFirstCardReplacesOne() = runComposeUiTest {
        val current = mutableStateOf(WheelUiState(isLoading = false))
        setContent { screen(current.value) }
        onNodeWithTag("empty-slot-0").assertIsDisplayed()
        onNodeWithTag("empty-slot-2").assertIsDisplayed()
        onNodeWithText("Your wheel starts here.").assertIsDisplayed()
        runOnIdle { current.value = state }
        onNodeWithTag("slot-0").assertIsDisplayed()
        onNodeWithTag("empty-slot-0").assertDoesNotExist()
        onNodeWithTag("empty-slot-2").assertIsDisplayed()
    }

    @Test
    fun caughtUpWithOnlyLearnedCardsShowsNoInventedReviewDateOrFirstCardPrompt() = runComposeUiTest {
        setContent { screen(WheelUiState(isLoading = false, cardCount = 1)) }
        onNodeWithText("All caught up").assertIsDisplayed()
        onNodeWithText("No more reviews scheduled.").assertIsDisplayed()
        onNodeWithText("Your wheel starts here.").assertDoesNotExist()
        onNodeWithText("Show answer").assertDoesNotExist()
    }

    @Test
    fun wideScreenKeepsTheCardToTheRight() = runComposeUiTest {
        setContent { Box(Modifier.size(1000.dp, 680.dp)) { screen(state) } }
        assertTrue(onNodeWithTag("question").getBoundsInRoot().left > onNodeWithTag("slot-0").getBoundsInRoot().right)
    }

    @Test
    fun phoneKeepsTheCardBelowTheWheel() = runComposeUiTest {
        setContent { Box(Modifier.size(400.dp, 820.dp)) { screen(state) } }
        val wheel = onNodeWithTag("wheel").getBoundsInRoot()
        val question = onNodeWithTag("question").getBoundsInRoot()
        // The wheel takes 45% of the height below the header, and never less than 156 dp (D-086).
        assertTrue(wheel.bottom - wheel.top > 300.dp)
        assertTrue(question.top > wheel.bottom)
        onNodeWithContentDescription("Wheel position, due cards then saved cards").assertDoesNotExist()
        onNodeWithText("Previous").assertDoesNotExist()
        onNodeWithText("Next").assertDoesNotExist()
    }

    @Test
    fun waitingCardExplainsTheMissingGradeActionsEvenAfterReveal() = runComposeUiTest {
        setContent {
            screen(
                state.copy(
                    selectedCard = SelectedCard(
                        card.copy(isAnswerShown = true),
                        "2026-12-01",
                        "joins tomorrow",
                        reviewStatus = "First review tomorrow",
                    ),
                ),
            )
        }
        onNodeWithText("First review tomorrow").assertIsDisplayed()
        onNodeWithText("You can read this card now. Grading is available when it is due.").assertIsDisplayed()
        onNodeWithText("Remembered").assertDoesNotExist()
    }

    @Test
    fun headerShowsTheNameAndHowManyCardsAreDue() = runComposeUiTest {
        val current = mutableStateOf(state.copy(dueCount = 2))
        setContent { screen(current.value) }
        onNodeWithText("own it").assertIsDisplayed()
        onNodeWithText("2 cards to revise").assertIsDisplayed()
        runOnIdle { current.value = state.copy(dueCount = 0) }
        onNodeWithText("Nothing due").assertIsDisplayed()
    }

    @Composable
    private fun screen(uiState: WheelUiState, events: MutableList<WheelUiEvent> = mutableListOf()) {
        WheelScreen(uiState, onUiEvent = { events += it }, onAddCard = {}, onAllCards = {}, onSettings = {})
    }
}
