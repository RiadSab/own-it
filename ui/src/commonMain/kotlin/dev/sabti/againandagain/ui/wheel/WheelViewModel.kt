package dev.sabti.againandagain.ui.wheel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.wheel.CardStatus
import dev.sabti.againandagain.core.wheel.ReviewDueResult
import dev.sabti.againandagain.core.wheel.ReviewUndo
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.UndoReviewResult
import dev.sabti.againandagain.core.wheel.dueAt
import dev.sabti.againandagain.core.wheel.statusAt
import dev.sabti.againandagain.ui.text.relativeDay
import dev.sabti.againandagain.ui.text.reviewStatusLabel
import dev.sabti.againandagain.ui.text.statusLabel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration

/** Selects saved cards without changing schedules, and records explicit answers to due cards. */
class WheelViewModel(
    private val wheel: RevisionWheel,
    private val utcOffset: () -> Duration,
    refreshSignals: Flow<Unit>,
) : ViewModel() {
    private val _uiState = MutableStateFlow(WheelUiState())
    val uiState = _uiState.asStateFlow()
    private val loading = Mutex()
    private val answering = Mutex()
    private var savedCards: List<Card> = emptyList()
    private var dueCount = 0
    private var undoReceipt: ReviewUndo? = null
    private var noticeSequence = 0L
    private val savedCardOffset: Int get() = if (savedCards.isNotEmpty() && dueCount == 0) 1 else 0

    init {
        viewModelScope.launch { reload() }
        viewModelScope.launch { refreshSignals.collect { reload() } }
    }

    fun onUiEvent(event: WheelUiEvent) {
        when (event) {
            is WheelUiEvent.ShowAnswer -> _uiState.update { state ->
                val selected = state.selectedCard
                if (selected?.card?.cardId != event.cardId) {
                    state
                } else {
                    state.copy(
                        selectedCard = selected.copy(
                            card = selected.card.copy(isAnswerShown = true, readingOpened = false),
                        ),
                    )
                }
            }

            is WheelUiEvent.ReadingOpened -> _uiState.update { state ->
                val selected = state.selectedCard
                if (selected?.canReview == true && selected.card.cardId == event.cardId &&
                    selected.card.reading?.url == event.url
                ) {
                    state.copy(
                        selectedCard = selected.copy(
                            card = selected.card.copy(readingOpened = true, isAnswerShown = false),
                        ),
                    )
                } else {
                    state
                }
            }

            is WheelUiEvent.MarkRevised -> viewModelScope.launch {
                completeReview(event.cardId, Recall.REVISED, event.url)
            }

            is WheelUiEvent.Answer -> viewModelScope.launch {
                completeReview(event.cardId, if (event.remembered) Recall.REMEMBERED else Recall.FORGOT)
            }

            is WheelUiEvent.Select -> publish(event.index, requestScroll = true, animated = event.animated)

            is WheelUiEvent.Scrolled -> publish(event.index)

            is WheelUiEvent.Undo -> viewModelScope.launch { undo(event.noticeId) }

            is WheelUiEvent.DismissNotice -> if (_uiState.value.notice?.id == event.noticeId) {
                undoReceipt = null
                _uiState.update { it.copy(notice = null) }
            }

            WheelUiEvent.NextDue -> publish(0, requestScroll = true)

            is WheelUiEvent.Refresh -> viewModelScope.launch { reload(event.selectCardId) }
        }
    }

    private suspend fun completeReview(cardId: String, recall: Recall, openedUrl: String? = null) = answering.withLock {
        val selected = _uiState.value.selectedCard ?: return@withLock
        val card = selected.card
        if (card.cardId != cardId || !selected.canReview) return@withLock
        if (recall == Recall.REVISED) {
            if (!card.readingOpened || openedUrl == null || card.reading?.url != openedUrl) return@withLock
        } else if (!card.isAnswerShown) {
            return@withLock
        }
        when (val result = wheel.reviewDue(cardId, recall, openedUrl)) {
            is ReviewDueResult.Reviewed -> {
                undoReceipt = result.undo
                val reviewed = result.undo.reviewed
                val action = if (recall == Recall.REVISED) "Revised" else "Reviewed"
                showNotice(
                    "$action: ${reviewed.topic}. ${statusLabel(reviewed, wheel.currentTime(), utcOffset())}.",
                    canUndo = true,
                )
                reload(returnToStart = true)
            }

            ReviewDueResult.SourceChanged -> {
                showNotice("The reading link changed. Open the updated link to mark it revised.")
                reload()
            }

            ReviewDueResult.NotDue, ReviewDueResult.CardNotFound -> reload()
        }
    }

    private suspend fun undo(noticeId: Long) = answering.withLock {
        if (_uiState.value.notice?.id != noticeId) return@withLock
        val receipt = undoReceipt ?: return@withLock
        undoReceipt = null
        when (val result = wheel.undoReview(receipt)) {
            is UndoReviewResult.Undone -> {
                showNotice("Review undone. This card is ready to revise again.")
                reload(selectCardId = result.card.id)
            }

            UndoReviewResult.Changed -> {
                showNotice("Cannot undo: this card has a newer review or schedule change.")
                reload()
            }

            UndoReviewResult.CardNotFound -> {
                showNotice("Cannot undo: this card was deleted.")
                reload()
            }
        }
    }

    private fun showNotice(message: String, canUndo: Boolean = false) {
        val notice = ReviewNotice(++noticeSequence, message, canUndo)
        _uiState.update { it.copy(notice = notice) }
    }

    private suspend fun reload(selectCardId: String? = null, returnToStart: Boolean = false) = loading.withLock {
        val previous = _uiState.value
        val now = wheel.currentTime()
        val cards = wheel.cards()
        val due = cards.dueAt(now)
        dueCount = due.size
        val dueIds = due.map { it.id }.toSet()
        savedCards = due + cards.filterNot { it.id in dueIds }
            .sortedWith(compareByDescending<Card> { it.createdAt }.thenBy { it.id })
        val wantedId = selectCardId ?: previous.selectedCard?.card?.cardId
        val preserved = savedCards.indexOfFirst { it.id == wantedId }.takeIf { it >= 0 }
        val reviewedElsewhere = previous.selectedCard?.canReview == true && wantedId !in dueIds
        val index = when {
            selectCardId != null && preserved != null -> preserved + savedCardOffset
            returnToStart || previous.isLoading || previous.selectedCard == null || reviewedElsewhere -> 0
            preserved != null -> preserved + savedCardOffset
            else -> previous.selectedIndex
        }
        publish(index, requestScroll = true, animated = false)
    }

    private fun publish(index: Int, requestScroll: Boolean = false, animated: Boolean = true) {
        val now = wheel.currentTime()
        val offset = utcOffset()
        val selectedIndex = index.coerceIn(0, (savedCards.lastIndex + savedCardOffset).coerceAtLeast(0))
        val card = savedCards.getOrNull(selectedIndex - savedCardOffset)
        val slots = (
            (selectedIndex - savedCardOffset - SLOT_RADIUS).coerceAtLeast(
                0,
            )..(selectedIndex - savedCardOffset + SLOT_RADIUS).coerceAtMost(savedCards.lastIndex)
            )
            .map { slotIndex ->
                val saved = savedCards[slotIndex]
                WheelSlot(
                    key = saved.id,
                    cardId = saved.id,
                    topic = saved.topic,
                    label = statusLabel(saved, now, offset),
                    position = slotIndex + savedCardOffset - selectedIndex,
                    kind = when {
                        slotIndex + savedCardOffset == selectedIndex -> SlotKind.CURRENT
                        saved.statusAt(now) == CardStatus.DUE -> SlotKind.DUE
                        else -> SlotKind.SAVED
                    },
                )
            }
        _uiState.update { state ->
            val previous = state.selectedCard?.card
            state.copy(
                isLoading = false,
                slots = slots,
                cardCount = savedCards.size,
                dueCount = dueCount,
                nextReviewLabel = savedCards.mapNotNull {
                    val schedule = it.schedule as? CardSchedule.Active
                    schedule?.let { active -> maxOf(it.joinsWheelAt, active.nextReviewAt) }
                }.minOrNull()?.let { "Next review ${relativeDay(now, it, offset)}" },
                selectedIndex = selectedIndex,
                selectedCard = card?.let {
                    val reading = it.source as? CardSource.Link
                    val sameQuestion = previous?.cardId == it.id && previous.question == it.question &&
                        previous.answer == it.answer
                    val canReview = it.statusAt(now) == CardStatus.DUE
                    SelectedCard(
                        card = ReviewCard(
                            cardId = it.id,
                            topic = it.topic,
                            question = it.question,
                            answer = it.answer,
                            isAnswerShown = sameQuestion && previous.isAnswerShown,
                            reading = reading,
                            readingOpened = canReview && sameQuestion && previous.readingOpened &&
                                previous.reading == reading,
                        ),
                        savedDate = (it.createdAt + offset).toString().substringBefore('T'),
                        status = statusLabel(it, now, offset),
                        canReview = canReview,
                        reviewStatus = reviewStatusLabel(it, now, offset),
                        readingHint = if (it.statusAt(now) == CardStatus.LEARNED) {
                            "You can revisit this card anytime. No review is scheduled."
                        } else {
                            "You can read this card now. Grading is available when it is due."
                        },
                    )
                },
                scrollRequest = if (requestScroll) {
                    WheelScrollRequest(selectedIndex, state.scrollRequest.sequence + 1, animated)
                } else {
                    state.scrollRequest
                },
            )
        }
    }

    private companion object {
        const val SLOT_RADIUS = LAST_VISIBLE_POSITION + 1
    }
}
