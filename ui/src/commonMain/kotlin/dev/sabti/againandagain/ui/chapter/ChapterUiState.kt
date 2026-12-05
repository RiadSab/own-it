package dev.sabti.againandagain.ui.chapter

/**
 * A chapter proposed to the user (D-078).
 *
 * @property title the proposed name, such as "Systole architecture".
 * @property cardCount how many cards it would hold.
 * @property isFromAssistant whether an assistant suggested it, rather than the app from a shared topic.
 */
data class ChapterSuggestionUi(val title: String, val cardCount: Int, val isFromAssistant: Boolean = false)

/**
 * The chapter being made in the dialog.
 *
 * @property problem why the chapter cannot be made yet, shown under the fields.
 */
data class ChapterDraft(
    val title: String = "",
    val cards: List<ChapterCandidate> = emptyList(),
    val problem: String? = null,
    val isSaving: Boolean = false,
) {
    /** The cards the chapter will hold. */
    val selectedIds: List<String> get() = cards.filter { it.isSelected }.map { it.cardId }
}

/** A card the user can keep in or leave out of the new chapter. */
data class ChapterCandidate(val cardId: String, val topic: String, val question: String, val isSelected: Boolean = true)

/** What the user does with a chapter suggestion and its dialog. */
sealed interface ChapterUiEvent {
    /** Opens the dialog for the suggestion. */
    data object Review : ChapterUiEvent

    /** Stops proposing this group of cards. */
    data object Dismiss : ChapterUiEvent

    /** Changes the chapter's name. */
    data class TitleChanged(val title: String) : ChapterUiEvent

    /** Keeps a card in, or leaves it out of, the chapter. */
    data class ToggleCard(val cardId: String) : ChapterUiEvent

    /** Makes the chapter. */
    data object Create : ChapterUiEvent

    /** Closes the dialog without making the chapter. */
    data object Cancel : ChapterUiEvent
}
