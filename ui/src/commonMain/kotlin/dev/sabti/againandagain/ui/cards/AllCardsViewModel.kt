package dev.sabti.againandagain.ui.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.wheel.CardStatus
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.statusAt
import dev.sabti.againandagain.ui.text.statusLabel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * Drives the list of every card, newest first.
 *
 * @param refreshSignals emits when the cards should be reloaded, such as after a change by another process.
 */
class AllCardsViewModel(
    private val wheel: RevisionWheel,
    private val utcOffset: () -> Duration,
    refreshSignals: Flow<Unit>,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AllCardsUiState())
    val uiState: StateFlow<AllCardsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { reload() }
        viewModelScope.launch { refreshSignals.collect { reload() } }
    }

    private suspend fun reload() {
        val now = wheel.currentTime()
        val offset = utcOffset()
        _uiState.value = AllCardsUiState(
            isLoading = false,
            cards = wheel.cards().sortedByDescending(Card::createdAt).map { card ->
                CardListItem(
                    cardId = card.id,
                    topic = card.topic,
                    // A chapter has no question of its own; its row says how many cards it holds (D-078).
                    question = if (card.isChapter) "Chapter · ${card.parts.size} cards" else card.question,
                    status = statusLabel(card, now, offset),
                    isDue = card.statusAt(now) == CardStatus.DUE,
                )
            },
        )
    }
}
