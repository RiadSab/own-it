package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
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
    private val review = ReviewCard(
        cardId = "card-1",
        topic = "Spring transactions",
        question = "What does REQUIRES_NEW do?",
        answer = "It suspends the outer transaction.",
    )
    private val slots = listOf(
        WheelSlot("old", "old", "Git rebase", "remembered", position = -1, kind = SlotKind.REMEMBERED),
        WheelSlot("card-1", "card-1", "Spring transactions", "due now", position = 0, kind = SlotKind.CURRENT),
        WheelSlot("card-2", "card-2", "SQL", "tomorrow", position = 1, kind = SlotKind.UPCOMING),
    )

    @Test
    fun questionComesFirstAndTheAnswerOnlyOnRequest() = runComposeUiTest {
        val events = mutableListOf<WheelUiEvent>()
        setContent { screen(WheelUiState(isLoading = false, slots = slots, dueCount = 1, review = review), events) }

        onNodeWithTag("question").assertIsDisplayed()
        onNodeWithText("1 card to revise").assertIsDisplayed()
        assertEquals(0, onAllNodesWithTag("answer").fetchSemanticsNodes().size)

        onNodeWithText("Show answer").performClick()

        assertEquals(listOf<WheelUiEvent>(WheelUiEvent.ShowAnswer(review.cardId, WheelMode.REVIEW)), events)
    }

    @Test
    fun revealedAnswerIsRatedRememberedOrForgot() = runComposeUiTest {
        val events = mutableListOf<WheelUiEvent>()
        setContent {
            screen(WheelUiState(isLoading = false, slots = slots, review = review.copy(isAnswerShown = true)), events)
        }

        onNodeWithText("It suspends the outer transaction.").assertIsDisplayed()
        onNodeWithText("Remembered").performClick()
        onNodeWithText("Forgot").performClick()

        assertEquals(
            listOf<WheelUiEvent>(
                WheelUiEvent.Answer(remembered = true, cardId = review.cardId),
                WheelUiEvent.Answer(remembered = false, cardId = review.cardId),
            ),
            events,
        )
    }

    @Test
    fun everySlotIsOnTheWheel() = runComposeUiTest {
        setContent { screen(WheelUiState(isLoading = false, slots = slots, review = review), mutableListOf()) }

        onNodeWithTag("slot--1").assertIsDisplayed()
        onNodeWithTag("slot-0").assertIsDisplayed()
        onNodeWithTag("slot-1").assertIsDisplayed()
        onNodeWithText("remembered").assertIsDisplayed()
    }

    @Test
    fun withNothingDueThePanelGivesTheNextReview() = runComposeUiTest {
        var addCardClicks = 0
        setContent {
            WheelScreen(
                uiState = WheelUiState(isLoading = false, slots = slots.drop(2), nextReviewLabel = "tomorrow"),
                onUiEvent = {},
                onAddCard = { addCardClicks++ },
                onAllCards = {},
                onSettings = {},
            )
        }

        onNodeWithText("Nothing to revise now.").assertIsDisplayed()
        onNodeWithText("Next review: tomorrow.").assertIsDisplayed()
        onNodeWithText("Nothing due").assertIsDisplayed()
        onNodeWithText("Add a card").performClick()

        assertEquals(1, addCardClicks)
    }

    @Test
    fun onAPhoneTheReviewPanelSitsBelowTheWheel() = runComposeUiTest {
        setContent {
            Box(modifier = Modifier.size(width = 400.dp, height = 820.dp)) {
                screen(WheelUiState(isLoading = false, slots = slots, review = review), mutableListOf())
            }
        }

        val current = onNodeWithTag("slot-0").getBoundsInRoot()
        val question = onNodeWithTag("question").getBoundsInRoot()
        assertTrue(question.top > current.bottom, "the question is below the wheel")
        onNodeWithText("Spring transactions · due now").assertIsDisplayed()
    }

    @Test
    fun onAWideScreenTheReviewPanelSitsBesideTheWheel() = runComposeUiTest {
        setContent {
            Box(modifier = Modifier.size(width = 1000.dp, height = 680.dp)) {
                screen(WheelUiState(isLoading = false, slots = slots, review = review), mutableListOf())
            }
        }

        val current = onNodeWithTag("slot-0").getBoundsInRoot()
        val question = onNodeWithTag("question").getBoundsInRoot()
        assertTrue(question.left > current.right, "the question is to the right of the wheel")
    }

    @Test
    fun emptyWheelSuggestsAddingACard() = runComposeUiTest {
        setContent { screen(WheelUiState(isLoading = false), mutableListOf()) }

        onNodeWithText(
            "The wheel is empty. Add a card, or ask your assistant a technical question.",
        ).assertIsDisplayed()
    }

    @Test
    fun browsingShowsTheSavedCardAndAnswerWithoutGradingControls() = runComposeUiTest {
        setContent {
            screen(
                WheelUiState(
                    isLoading = false,
                    mode = WheelMode.BROWSE,
                    cardCount = 40,
                    browseIndex = 39,
                    browsedCard = BrowsedCard(review.copy(isAnswerShown = true), "2026-06-01", "learned"),
                ),
                mutableListOf(),
            )
        }

        onNodeWithTag("question").assertIsDisplayed()
        onNodeWithTag("answer").assertIsDisplayed()
        onNodeWithText("Saved 2026-06-01 · learned").assertIsDisplayed()
        onNodeWithText("40 of 40").assertIsDisplayed()
        onNodeWithText("Remembered").assertDoesNotExist()
        onNodeWithText("Forgot").assertDoesNotExist()
    }

    @Test
    fun browsingNavigationSelectsSavedCards() = runComposeUiTest {
        val events = mutableListOf<WheelUiEvent>()
        setContent {
            screen(
                WheelUiState(isLoading = false, mode = WheelMode.BROWSE, cardCount = 40, browseIndex = 20),
                events,
            )
        }

        onNodeWithText("Newer").performClick()
        onNodeWithText("Older").performClick()
        onNodeWithText("Review").performClick()

        assertEquals(
            listOf(WheelUiEvent.BrowseTo(19), WheelUiEvent.BrowseTo(21), WheelUiEvent.ChangeMode(WheelMode.REVIEW)),
            events,
        )
    }

    @Composable
    private fun screen(uiState: WheelUiState, events: MutableList<WheelUiEvent>) {
        WheelScreen(uiState = uiState, onUiEvent = { events += it }, onAddCard = {}, onAllCards = {}, onSettings = {})
    }
}
