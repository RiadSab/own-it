package dev.sabti.againandagain.ui.wheel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.wheel.CardStatus
import dev.sabti.againandagain.core.wheel.ReviewResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.dueAt
import dev.sabti.againandagain.core.wheel.statusAt
import dev.sabti.againandagain.ui.text.relativeDay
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
                        selectedCard = selected.copy(card = selected.card.copy(isAnswerShown = true)),
                    )
                }
            }

            is WheelUiEvent.Answer -> viewModelScope.launch { answer(event) }

            is WheelUiEvent.Select -> publish(event.index, requestScroll = true, animated = event.animated)

            is WheelUiEvent.Scrolled -> publish(event.index)

            WheelUiEvent.NextDue -> publish(0, requestScroll = true)

            is WheelUiEvent.Refresh -> viewModelScope.launch { reload(event.selectCardId) }
        }
    }

    private suspend fun answer(event: WheelUiEvent.Answer) = answering.withLock {
        val selected = _uiState.value.selectedCard ?: return@withLock
        if (selected.card.cardId != event.cardId || !selected.canReview || !selected.card.isAnswerShown) return@withLock
        // Refresh the eligibility before writing: another device may have reviewed or deleted the card.
        val current = wheel.find(event.cardId) ?: return@withLock reload()
        if (current.statusAt(wheel.currentTime()) != CardStatus.DUE) return@withLock reload()
        val recall = if (event.remembered) Recall.REMEMBERED else Recall.FORGOT
        if (wheel.review(event.cardId, recall) is ReviewResult.Reviewed) {
            reload(returnToStart = true)
        }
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
                    SelectedCard(
                        card = ReviewCard(
                            cardId = it.id,
                            topic = it.topic,
                            question = it.question,
                            answer = it.answer,
                            isAnswerShown = previous?.cardId == it.id && previous.question == it.question &&
                                previous.answer == it.answer && previous.isAnswerShown,
                        ),
                        savedDate = (it.createdAt + offset).toString().substringBefore('T'),
                        status = statusLabel(it, now, offset),
                        canReview = it.statusAt(now) == CardStatus.DUE,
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
