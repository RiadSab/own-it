package dev.sabti.againandagain.ui.cards

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Text(text = "All cards", style = MaterialTheme.typography.headlineSmall)
        }
        when {
            uiState.isLoading -> Text("Loading…", modifier = Modifier.padding(16.dp))

            uiState.cards.isEmpty() -> Text("No card yet.", modifier = Modifier.padding(16.dp))

            else -> LazyColumn {
                items(uiState.cards, key = { it.cardId }) { card ->
                    CardRow(card = card, onClick = { onOpenCard(card.cardId) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun CardRow(card: CardListItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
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
        Text(text = card.status, style = MaterialTheme.typography.labelMedium)
    }
}
