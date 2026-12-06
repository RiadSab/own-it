package dev.sabti.againandagain.ui.wheel

import dev.sabti.againandagain.ui.chapter.ChapterUiEvent

/** What the user does on the wheel screen. */
sealed interface WheelUiEvent {
    data class ShowAnswer(val cardId: String) : WheelUiEvent
    data class ReadingOpened(val cardId: String, val url: String) : WheelUiEvent
    data class MarkRevised(val cardId: String, val url: String) : WheelUiEvent
    data class Answer(val remembered: Boolean, val cardId: String) : WheelUiEvent
    data class Select(val index: Int, val animated: Boolean = true) : WheelUiEvent
    data class Scrolled(val index: Int) : WheelUiEvent
    data class Undo(val noticeId: Long) : WheelUiEvent
    data class DismissNotice(val noticeId: Long) : WheelUiEvent
    data class Refresh(val selectCardId: String? = null) : WheelUiEvent

    /** Fills an empty wheel with the sample cards and selects the one due now (D-093). */
    data object AddSampleCards : WheelUiEvent
    data class Chapter(val event: ChapterUiEvent) : WheelUiEvent
}
