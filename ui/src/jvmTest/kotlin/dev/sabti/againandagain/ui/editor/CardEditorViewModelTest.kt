package dev.sabti.againandagain.ui.editor

import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.ui.TestWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

@OptIn(ExperimentalCoroutinesApi::class)
class CardEditorViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val testWheel = TestWheel(dispatcher)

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
    fun newCardWithBlankFieldsIsNotSaved() = runTest(dispatcher) {
        val viewModel = CardEditorViewModel(testWheel.wheel, cardId = null)
        viewModel.onUiEvent(CardEditorUiEvent.TopicChanged("SQL"))

        viewModel.onUiEvent(CardEditorUiEvent.Save)
        advanceUntilIdle()

        assertEquals(
            listOf(NewCardProblem.BLANK_QUESTION, NewCardProblem.BLANK_ANSWER),
            viewModel.uiState.value.problems,
        )
        assertFalse(viewModel.uiState.value.isDone)
        assertEquals(emptyList(), testWheel.wheel.cards())
    }

    @Test
    fun newCardIsSavedWithItsLink() = runTest(dispatcher) {
        val viewModel = CardEditorViewModel(testWheel.wheel, cardId = null)
        viewModel.onUiEvent(CardEditorUiEvent.TopicChanged("SQL"))
        viewModel.onUiEvent(CardEditorUiEvent.QuestionChanged("What is a covering index?"))
        viewModel.onUiEvent(CardEditorUiEvent.AnswerChanged("An index that holds every column the query reads."))
        viewModel.onUiEvent(CardEditorUiEvent.SourceUrlChanged(" https://sqlite.org/queryplanner.html "))

        viewModel.onUiEvent(CardEditorUiEvent.Save)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isDone)
        val card = testWheel.wheel.cards().single()
        assertEquals("What is a covering index?", card.question)
        assertEquals(CardSource.Link("https://sqlite.org/queryplanner.html"), card.source)
        assertEquals(card.id, viewModel.uiState.value.savedCardId)
    }

    @Test
    fun tappingSaveTwiceCreatesOnlyOneCard() = runTest(dispatcher) {
        val viewModel = CardEditorViewModel(
            testWheel.wheel,
            cardId = null,
            draft = CardDraft(topic = "SQL", question = "What is an index?", answer = "A lookup structure."),
        )
        viewModel.onUiEvent(CardEditorUiEvent.Save)
        viewModel.onUiEvent(CardEditorUiEvent.Save)
        advanceUntilIdle()
        assertEquals(1, testWheel.wheel.cards().size)
        assertTrue(viewModel.uiState.value.isDone)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun sharedDraftFillsInTheNewCard() = runTest(dispatcher) {
        val draft = CardDraft(topic = "Spring docs", sourceUrl = "https://docs.spring.io/tx.html")
        val viewModel = CardEditorViewModel(testWheel.wheel, cardId = null, draft = draft)

        assertEquals("Spring docs", viewModel.uiState.value.topic)
        assertEquals("https://docs.spring.io/tx.html", viewModel.uiState.value.sourceUrl)
        viewModel.onUiEvent(CardEditorUiEvent.QuestionChanged("What does REQUIRES_NEW do?"))
        viewModel.onUiEvent(CardEditorUiEvent.AnswerChanged("It suspends the outer transaction."))
        viewModel.onUiEvent(CardEditorUiEvent.Save)
        advanceUntilIdle()

        assertEquals(CardSource.Link("https://docs.spring.io/tx.html"), testWheel.wheel.cards().single().source)
    }

    @Test
    fun existingCardIsLoadedAndEdited() = runTest(dispatcher) {
        val id = testWheel.add("SQL", question = "What is an index?")
        val viewModel = CardEditorViewModel(testWheel.wheel, cardId = id)
        advanceUntilIdle()
        assertEquals("What is an index?", viewModel.uiState.value.question)

        viewModel.onUiEvent(CardEditorUiEvent.QuestionChanged("What is a covering index?"))
        viewModel.onUiEvent(CardEditorUiEvent.Save)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isDone)
        assertEquals("What is a covering index?", testWheel.wheel.find(id)?.question)
        assertEquals(CardSource.Chat, testWheel.wheel.find(id)?.source)
    }

    @Test
    fun deletingNeedsAConfirmation() = runTest(dispatcher) {
        val id = testWheel.add("SQL")
        val viewModel = CardEditorViewModel(testWheel.wheel, cardId = id)
        advanceUntilIdle()

        viewModel.onUiEvent(CardEditorUiEvent.Delete)
        assertTrue(viewModel.uiState.value.isDeleteConfirmationShown)
        viewModel.onUiEvent(CardEditorUiEvent.CancelDelete)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isDeleteConfirmationShown)
        assertEquals(id, testWheel.wheel.find(id)?.id)

        viewModel.onUiEvent(CardEditorUiEvent.Delete)
        viewModel.onUiEvent(CardEditorUiEvent.ConfirmDelete)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isDone)
        assertNull(testWheel.wheel.find(id))
    }

    @Test
    fun newCardCannotBeDeleted() = runTest(dispatcher) {
        val viewModel = CardEditorViewModel(testWheel.wheel, cardId = null)

        viewModel.onUiEvent(CardEditorUiEvent.Delete)

        assertFalse(viewModel.uiState.value.isDeleteConfirmationShown)
    }

    @Test
    fun missingCardIsReported() = runTest(dispatcher) {
        val viewModel = CardEditorViewModel(testWheel.wheel, cardId = "gone")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isNotFound)
    }
}
