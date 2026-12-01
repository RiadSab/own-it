package dev.sabti.againandagain.ui.wheel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.wheel.CardStatus
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.dueAt
import dev.sabti.againandagain.core.wheel.statusAt
import dev.sabti.againandagain.core.wheel.wheelQueueAt
import dev.sabti.againandagain.ui.text.relativeDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Drives the wheel screen: loads the half-wheel, reveals answers and records reviews.
 *
 * @param refreshSignals emits when the cards should be reloaded, such as after a change by another process.
 */
class WheelViewModel(
    private val wheel: RevisionWheel,
    private val utcOffset: () -> Duration,
    refreshSignals: Flow<Unit>,
) : ViewModel() {
    private val _uiState = MutableStateFlow(WheelUiState())
    val uiState: StateFlow<WheelUiState> = _uiState.asStateFlow()

    // Cards reviewed in this sitting, most recent first; they sit above the pointer.
    private val reviewed = mutableListOf<ReviewedCard>()
    private val loading = Mutex()
    private val answering = Mutex()

    init {
        viewModelScope.launch { reload() }
        viewModelScope.launch { refreshSignals.collect { reload() } }
    }

    /** Handles what the user does on the screen. */
    fun onUiEvent(event: WheelUiEvent) {
        when (event) {
            WheelUiEvent.ShowAnswer -> _uiState.update { state ->
                state.copy(review = state.review?.copy(isAnswerShown = true))
            }

            is WheelUiEvent.Answer -> {
                // The answer counts for the card on screen when the user tapped, and only once.
                val review = _uiState.value.review ?: return
                viewModelScope.launch { answer(review, event.remembered) }
            }

            WheelUiEvent.Refresh -> viewModelScope.launch { reload() }
        }
    }

    private suspend fun answer(review: ReviewCard, remembered: Boolean) {
        answering.withLock {
            if (_uiState.value.review?.cardId != review.cardId) return
            val recall = if (remembered) Recall.REMEMBERED else Recall.FORGOT
            wheel.review(review.cardId, recall)
            reviewed.add(0, ReviewedCard(review.cardId, review.topic, recall))
            if (reviewed.size > MAX_REVIEWED_SHOWN) reviewed.removeAt(reviewed.lastIndex)
            reload()
        }
    }

    private suspend fun reload() = loading.withLock {
        val now = wheel.currentTime()
        val offset = utcOffset()
        val cards = wheel.cards()
        val savedIds = cards.map { it.id }.toSet()
        reviewed.removeAll { it.cardId !in savedIds }
        // A card reviewed in this sitting stays above the pointer only, so that no card shows twice.
        val reviewedIds = reviewed.map { it.cardId }.toSet()
        val queue = cards.filterNot { it.id in reviewedIds }.wheelQueueAt(now)
        val current = queue.firstOrNull()?.takeIf { it.statusAt(now) == CardStatus.DUE }
        // The next review counts every card, the ones just reviewed included.
        val nextReviewLabel = if (current == null) {
            cards.wheelQueueAt(now).firstOrNull()?.nextReviewAt()?.let { relativeDay(now, it, offset) }
        } else {
            null
        }

        val reviewedSlots = reviewed.mapIndexed { index, card ->
            WheelSlot(
                key = card.cardId,
                cardId = card.cardId,
                topic = cards.first { it.id == card.cardId }.topic,
                label = if (card.recall == Recall.REMEMBERED) "remembered" else "forgot",
                position = -(index + 1),
                kind = if (card.recall == Recall.REMEMBERED) SlotKind.REMEMBERED else SlotKind.FORGOT,
            )
        }
        val queueSlots = queue.mapIndexed { index, card ->
            WheelSlot(
                key = card.id,
                cardId = card.id,
                topic = card.topic,
                label = slotLabel(card, now, offset),
                position = index,
                kind = when {
                    card == current -> SlotKind.CURRENT
                    card.statusAt(now) == CardStatus.DUE -> SlotKind.DUE
                    else -> SlotKind.UPCOMING
                },
            )
        }

        _uiState.update { state ->
            WheelUiState(
                isLoading = false,
                slots = reviewedSlots + queueSlots,
                dueCount = cards.dueAt(now).size,
                review = current?.toReviewCard(keepAnswerShown = state.review),
                nextReviewLabel = nextReviewLabel,
                cardCount = cards.size,
            )
        }
    }

    private fun slotLabel(card: Card, now: Instant, offset: Duration): String = when (card.statusAt(now)) {
        CardStatus.DUE -> "due now"
        CardStatus.WAITING -> "joins ${relativeDay(now, card.joinsWheelAt, offset)}"
        CardStatus.SCHEDULED, CardStatus.LEARNED -> card.nextReviewAt()?.let { relativeDay(now, it, offset) }.orEmpty()
    }

    private fun Card.nextReviewAt(): Instant? = (schedule as? CardSchedule.Active)?.nextReviewAt

    private fun Card.toReviewCard(keepAnswerShown: ReviewCard?): ReviewCard = ReviewCard(
        cardId = id,
        topic = topic,
        question = question,
        answer = answer,
        isAnswerShown = keepAnswerShown?.cardId == id && keepAnswerShown.isAnswerShown,
    )

    private data class ReviewedCard(val cardId: String, val topic: String, val recall: Recall)

    private companion object {
        /** Slots -1 to -6 above the pointer. */
        const val MAX_REVIEWED_SHOWN = 6
    }
}
