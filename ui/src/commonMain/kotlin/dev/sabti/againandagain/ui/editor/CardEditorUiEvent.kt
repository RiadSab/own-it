package dev.sabti.againandagain.ui.editor

/** What the user does in the card editor. */
sealed interface CardEditorUiEvent {
    /** Changes the topic. */
    data class TopicChanged(val topic: String) : CardEditorUiEvent

    /** Changes the question. */
    data class QuestionChanged(val question: String) : CardEditorUiEvent

    /** Changes the answer. */
    data class AnswerChanged(val answer: String) : CardEditorUiEvent

    /** Changes the optional link. */
    data class SourceUrlChanged(val sourceUrl: String) : CardEditorUiEvent

    /** Saves the card. */
    data object Save : CardEditorUiEvent

    /** Asks to delete the card, which shows a confirmation first. */
    data object Delete : CardEditorUiEvent

    /** Confirms deleting the card. */
    data object ConfirmDelete : CardEditorUiEvent

    /** Keeps the card after all. */
    data object CancelDelete : CardEditorUiEvent

    /** Splits the chapter back into its cards (D-078). */
    data object Split : CardEditorUiEvent
}
