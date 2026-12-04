package dev.sabti.againandagain.ui.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.ui.theme.ScreenScaffold
import dev.sabti.againandagain.ui.theme.StatusPill
import dev.sabti.againandagain.ui.theme.StatusTone

/** Every card with its status; a click opens the card in the editor. */
@Composable
fun AllCardsScreen(
    viewModel: AllCardsViewModel,
    onOpenCard: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AllCardsScreen(uiState = uiState, onOpenCard = onOpenCard, onBack = onBack, modifier = modifier)
}

/** The list of every card for a given [uiState], used by previews and tests. */
@Composable
fun AllCardsScreen(
    uiState: AllCardsUiState,
    onOpenCard: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(
        title = "All cards",
        onBack = onBack,
        modifier = modifier,
        subtitle = cardCount(uiState),
        isScrollable = false,
    ) {
        when {
            uiState.isLoading -> Text("Loading…", modifier = Modifier.padding(16.dp))

            uiState.cards.isEmpty() -> Text("No card yet.", modifier = Modifier.padding(16.dp))

            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.cards, key = { it.cardId }) { card ->
                    CardRow(card = card, onClick = { onOpenCard(card.cardId) })
                }
            }
        }
    }
}

private fun cardCount(uiState: AllCardsUiState): String? = when {
    uiState.isLoading || uiState.cards.isEmpty() -> null
    uiState.cards.size == 1 -> "1 saved card"
    else -> "${uiState.cards.size} saved cards"
}

@Composable
private fun CardRow(card: CardListItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.topic,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = card.question,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusPill(text = card.status, tone = if (card.isDue) StatusTone.DUE else StatusTone.NEUTRAL)
        }
    }
}
