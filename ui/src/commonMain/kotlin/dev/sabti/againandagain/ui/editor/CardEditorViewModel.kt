package dev.sabti.againandagain.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.wheel.AddCardResult
import dev.sabti.againandagain.core.wheel.DeleteCardResult
import dev.sabti.againandagain.core.wheel.EditCardResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the card editor: creates a card, or edits and deletes the card with [cardId] (D-040).
 *
 * @param draft texts that fill in a new card, such as what another app shared (D-046).
 */
class CardEditorViewModel(private val wheel: RevisionWheel, private val cardId: String?, draft: CardDraft? = null) :
    ViewModel() {
    private val _uiState = MutableStateFlow(
        CardEditorUiState(
            cardId = cardId,
            isLoading = cardId != null,
            topic = draft?.topic.orEmpty(),
            question = draft?.question.orEmpty(),
            answer = draft?.answer.orEmpty(),
            sourceUrl = draft?.sourceUrl.orEmpty(),
        ),
    )
    val uiState: StateFlow<CardEditorUiState> = _uiState.asStateFlow()

    init {
        if (cardId != null) viewModelScope.launch { load(cardId) }
    }

    /** Handles what the user does in the editor. */
    fun onUiEvent(event: CardEditorUiEvent) {
        when (event) {
            is CardEditorUiEvent.TopicChanged -> _uiState.update { it.copy(topic = event.topic) }
            is CardEditorUiEvent.QuestionChanged -> _uiState.update { it.copy(question = event.question) }
            is CardEditorUiEvent.AnswerChanged -> _uiState.update { it.copy(answer = event.answer) }
            is CardEditorUiEvent.SourceUrlChanged -> _uiState.update { it.copy(sourceUrl = event.sourceUrl) }
            CardEditorUiEvent.Save -> viewModelScope.launch { save() }
            CardEditorUiEvent.Delete -> _uiState.update { it.copy(isDeleteConfirmationShown = cardId != null) }
            CardEditorUiEvent.CancelDelete -> _uiState.update { it.copy(isDeleteConfirmationShown = false) }
            CardEditorUiEvent.ConfirmDelete -> viewModelScope.launch { delete() }
        }
    }

    private suspend fun load(id: String) {
        val card = wheel.find(id)
        _uiState.update { state ->
            if (card == null) {
                state.copy(isLoading = false, isNotFound = true)
            } else {
                state.copy(
                    isLoading = false,
                    topic = card.topic,
                    question = card.question,
                    answer = card.answer,
                    sourceUrl = (card.source as? CardSource.Link)?.url.orEmpty(),
                )
            }
        }
    }

    private suspend fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isDone) return
        _uiState.update { it.copy(isSaving = true) }
        val texts = NewCard(
            topic = state.topic,
            question = state.question,
            answer = state.answer,
            source = state.sourceUrl.trim().takeIf { it.isNotEmpty() }?.let(CardSource::Link) ?: CardSource.Chat,
        )
        if (cardId == null) {
            when (val result = wheel.add(texts)) {
                is AddCardResult.Added -> _uiState.update {
                    it.copy(problems = emptyList(), isDone = true, isSaving = false, savedCardId = result.card.id)
                }

                is AddCardResult.Invalid -> _uiState.update { it.copy(problems = result.problems, isSaving = false) }
            }
        } else {
            when (val result = wheel.edit(cardId, texts)) {
                is EditCardResult.Edited -> _uiState.update {
                    it.copy(problems = emptyList(), isDone = true, isSaving = false, savedCardId = result.card.id)
                }

                is EditCardResult.Invalid -> _uiState.update { it.copy(problems = result.problems, isSaving = false) }

                EditCardResult.CardNotFound -> _uiState.update { it.copy(isNotFound = true, isSaving = false) }
            }
        }
    }

    private suspend fun delete() {
        val id = cardId ?: return
        when (wheel.delete(id)) {
            DeleteCardResult.Deleted -> _uiState.update { it.copy(isDeleteConfirmationShown = false, isDone = true) }

            DeleteCardResult.CardNotFound -> _uiState.update {
                it.copy(isDeleteConfirmationShown = false, isNotFound = true)
            }
        }
    }
}
