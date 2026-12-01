package dev.sabti.againandagain.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.sabti.againandagain.core.card.NewCardProblem
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CardEditorScreenTest {
    @Test
    fun typingAndSavingSendEvents() = runComposeUiTest {
        val events = mutableListOf<CardEditorUiEvent>()
        var uiState by mutableStateOf(CardEditorUiState())
        setContent {
            CardEditorScreen(
                uiState = uiState,
                onUiEvent = { event ->
                    events += event
                    // Keeps the typed text, as the view model does.
                    if (event is CardEditorUiEvent.TopicChanged) uiState = uiState.copy(topic = event.topic)
                },
                onBack = {},
            )
        }

        onNodeWithText("New card").assertIsDisplayed()
        onNodeWithTag("topic").performTextInput("SQL")
        onNodeWithText("Save").performClick()

        assertEquals(listOf<CardEditorUiEvent>(CardEditorUiEvent.TopicChanged("SQL"), CardEditorUiEvent.Save), events)
    }

    @Test
    fun problemsAreShownNextToTheirFields() = runComposeUiTest {
        val uiState = CardEditorUiState(problems = listOf(NewCardProblem.BLANK_QUESTION, NewCardProblem.BLANK_ANSWER))
        setContent { CardEditorScreen(uiState = uiState, onUiEvent = {}, onBack = {}) }

        onNodeWithText("Write the question to ask at each review.").assertIsDisplayed()
        onNodeWithText("Write the answer to remember.").assertIsDisplayed()
    }

    @Test
    fun onlyAnExistingCardCanBeDeleted() = runComposeUiTest {
        var uiState by mutableStateOf(CardEditorUiState())
        setContent { CardEditorScreen(uiState = uiState, onUiEvent = {}, onBack = {}) }
        assertEquals(0, onAllNodesWithText("Delete card").fetchSemanticsNodes().size)

        uiState = CardEditorUiState(cardId = "card-1", topic = "SQL")

        onNodeWithText("Edit card").assertIsDisplayed()
        onNodeWithText("Delete card").assertIsDisplayed()
    }

    @Test
    fun deletingAsksForAConfirmation() = runComposeUiTest {
        val events = mutableListOf<CardEditorUiEvent>()
        val uiState = CardEditorUiState(cardId = "card-1", topic = "SQL", isDeleteConfirmationShown = true)
        setContent { CardEditorScreen(uiState = uiState, onUiEvent = { events += it }, onBack = {}) }

        onNodeWithText("Delete this card?").assertIsDisplayed()
        onNodeWithText("Keep").performClick()
        onNodeWithText("Delete").performClick()

        assertEquals(listOf<CardEditorUiEvent>(CardEditorUiEvent.CancelDelete, CardEditorUiEvent.ConfirmDelete), events)
    }
}
