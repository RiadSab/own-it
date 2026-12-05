package dev.sabti.againandagain.ui.editor

import dev.sabti.againandagain.core.card.NewCardProblem

/**
 * What the card editor shows, for a new card or for an existing one.
 *
 * @property cardId the card being edited, or `null` for a new card.
 * @property sourceUrl an optional link; left empty, the card counts as saved from a chat.
 * @property problems what prevents saving, shown next to each field.
 * @property isDeleteConfirmationShown whether the user is asked to confirm deleting the card.
 * @property isDone whether the card was saved or deleted, so the screen can close.
 * @property isNotFound whether the card to edit no longer exists.
 * @property chapterQuestions the questions of the chapter being edited, which only renames it (D-078); `null` for a
 * card.
 */
data class CardEditorUiState(
    val cardId: String? = null,
    val isLoading: Boolean = false,
    val topic: String = "",
    val question: String = "",
    val answer: String = "",
    val sourceUrl: String = "",
    val problems: List<NewCardProblem> = emptyList(),
    val isDeleteConfirmationShown: Boolean = false,
    val isDone: Boolean = false,
    val isSaving: Boolean = false,
    val savedCardId: String? = null,
    val isNotFound: Boolean = false,
    val chapterQuestions: List<String>? = null,
) {
    /** Whether a chapter is being edited. */
    val isChapter: Boolean get() = chapterQuestions != null
}
