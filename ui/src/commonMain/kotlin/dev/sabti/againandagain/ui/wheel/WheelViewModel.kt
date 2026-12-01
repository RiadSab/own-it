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
import dev.sabti.againandagain.ui.text.statusLabel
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
    private var savedCards: List<Card> = emptyList()

    init {
        viewModelScope.launch { reload() }
        viewModelScope.launch { refreshSignals.collect { reload() } }
    }

    /** Handles what the user does on the screen. */
    fun onUiEvent(event: WheelUiEvent) {
        when (event) {
            is WheelUiEvent.ShowAnswer -> _uiState.update { state ->
                val selected = if (state.mode == WheelMode.BROWSE) state.browsedCard?.card else state.review
                if ((event.cardId != null && event.cardId != selected?.cardId) ||
                    (event.mode != null && event.mode != state.mode)
                ) {
                    return@update state
                }
                if (state.mode == WheelMode.BROWSE) {
                    state.copy(
                        browsedCard = state.browsedCard?.let {
                            it.copy(card = it.card.copy(isAnswerShown = true))
                        },
                    )
                } else {
                    state.copy(review = state.review?.copy(isAnswerShown = true))
                }
            }

            is WheelUiEvent.Answer -> {
                // The answer counts for the card on screen when the user tapped, and only once.
                val state = _uiState.value
                if (state.mode != WheelMode.REVIEW) return
                val review = state.review ?: return
                if (event.cardId != null && event.cardId != review.cardId) return
                viewModelScope.launch { answer(review, event.remembered) }
            }

            is WheelUiEvent.ChangeMode -> publish(mode = event.mode)

            is WheelUiEvent.BrowseTo -> publish(
                browseIndex = event.index,
                requestScroll = true,
                animated = event.animated,
            )

            is WheelUiEvent.BrowseScrolled -> {
                if (_uiState.value.mode == WheelMode.BROWSE) publish(browseIndex = event.index)
            }

            WheelUiEvent.Refresh -> viewModelScope.launch { reload() }
        }
    }

    private suspend fun answer(review: ReviewCard, remembered: Boolean) {
        answering.withLock {
            val state = _uiState.value
            if (state.mode != WheelMode.REVIEW || state.review?.cardId != review.cardId) return
            val recall = if (remembered) Recall.REMEMBERED else Recall.FORGOT
            wheel.review(review.cardId, recall)
            reviewed.add(0, ReviewedCard(review.cardId, review.topic, recall))
            if (reviewed.size > MAX_REVIEWED_SHOWN) reviewed.removeAt(reviewed.lastIndex)
            reload()
        }
    }

    private suspend fun reload() = loading.withLock {
        savedCards = wheel.cards().sortedWith(compareByDescending<Card> { it.createdAt }.thenBy { it.id })
        val savedIds = savedCards.map { it.id }.toSet()
        reviewed.removeAll { it.cardId !in savedIds }
        publish(preserveSelection = true)
    }

    private fun publish(
        browseIndex: Int? = null,
        mode: WheelMode? = null,
        requestScroll: Boolean = false,
        preserveSelection: Boolean = false,
        animated: Boolean = true,
    ) {
        val now = wheel.currentTime()
        val offset = utcOffset()
        val cards = savedCards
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
            val preservedIndex = if (preserveSelection) {
                cards.indexOfFirst { it.id == state.browsedCard?.card?.cardId }.takeIf { it >= 0 }
            } else {
                null
            }
            val index = (browseIndex ?: preservedIndex ?: state.browseIndex).coerceIn(
                0,
                (cards.size - 1).coerceAtLeast(0),
            )
            val selected = cards.getOrNull(index)
            val nextMode = mode ?: state.mode
            val selectionMoved = index != state.browseIndex || selected?.id != state.browsedCard?.card?.cardId
            val needsScroll = requestScroll || (preserveSelection && selectionMoved)
            val scrollRequest = if (needsScroll) {
                BrowseScrollRequest(
                    index,
                    state.browseScrollRequest.sequence + 1,
                    animated =
                    animated && !preserveSelection,
                )
            } else {
                state.browseScrollRequest
            }
            val slots = if (nextMode == WheelMode.BROWSE) {
                browseSlots(index, now, offset)
            } else {
                reviewedSlots + queueSlots
            }
            WheelUiState(
                isLoading = false,
                slots = slots,
                dueCount = cards.dueAt(now).size,
                review = current?.toReviewCard(keepAnswerShown = state.review),
                nextReviewLabel = nextReviewLabel,
                cardCount = cards.size,
                mode = nextMode,
                browseIndex = index,
                browsedCard = selected?.let { card ->
                    BrowsedCard(
                        card = card.toReviewCard(keepAnswerShown = state.browsedCard?.card),
                        savedDate = (card.createdAt + offset).toString().substringBefore('T'),
                        status = statusLabel(card, now, offset),
                    )
                },
                browseScrollRequest = scrollRequest,
            )
        }
    }

    private fun browseSlots(index: Int, now: Instant, offset: Duration): List<WheelSlot> =
        ((index - BROWSE_RADIUS).coerceAtLeast(0)..(index + BROWSE_RADIUS).coerceAtMost(savedCards.lastIndex))
            .map { cardIndex ->
                val card = savedCards[cardIndex]
                WheelSlot(
                    key = card.id,
                    cardId = card.id,
                    topic = card.topic,
                    label = statusLabel(card, now, offset),
                    position = cardIndex - index,
                    kind = if (cardIndex == index) SlotKind.CURRENT else SlotKind.SAVED,
                )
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
        isAnswerShown = keepAnswerShown?.cardId == id && keepAnswerShown.question == question &&
            keepAnswerShown.answer == answer && keepAnswerShown.isAnswerShown,
    )

    private data class ReviewedCard(val cardId: String, val topic: String, val recall: Recall)

    private companion object {
        /** Slots -1 to -6 above the pointer. */
        const val MAX_REVIEWED_SHOWN = 6
        const val BROWSE_RADIUS = LAST_VISIBLE_POSITION + 1
    }
}
