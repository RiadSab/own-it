package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.AppInfo

/** The home screen: the half-wheel on the left and the review panel on the right. */
@Composable
fun WheelScreen(
    viewModel: WheelViewModel,
    onAddCard: () -> Unit,
    onAllCards: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Coming back from another screen, the cards may have changed.
    LaunchedEffect(Unit) { viewModel.onUiEvent(WheelUiEvent.Refresh) }
    WheelScreen(
        uiState = uiState,
        onUiEvent = viewModel::onUiEvent,
        onAddCard = onAddCard,
        onAllCards = onAllCards,
        onSettings = onSettings,
        modifier = modifier,
    )
}

/** The wheel screen for a given [uiState], used by previews and tests. */
@Composable
fun WheelScreen(
    uiState: WheelUiState,
    onUiEvent: (WheelUiEvent) -> Unit,
    onAddCard: () -> Unit,
    onAllCards: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = AppInfo.NAME, style = MaterialTheme.typography.titleLarge)
            Text(
                text = dueText(uiState),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            TextButton(onClick = onAddCard) { Text("Add card") }
            TextButton(onClick = onAllCards) { Text("All cards") }
            TextButton(onClick = onSettings) { Text("Settings") }
        }
        Row(modifier = Modifier.fillMaxSize()) {
            HalfWheel(slots = uiState.slots, modifier = Modifier.weight(0.45f))
            Box(
                modifier = Modifier.weight(0.55f).fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (!uiState.isLoading) {
                    ReviewPanel(
                        review = uiState.review,
                        nextReviewLabel = uiState.nextReviewLabel,
                        onUiEvent = onUiEvent,
                        onAddCard = onAddCard,
                    )
                }
            }
        }
    }
}

private fun dueText(uiState: WheelUiState): String = when {
    uiState.isLoading -> ""
    uiState.dueCount == 0 -> "Nothing due"
    uiState.dueCount == 1 -> "1 card to revise"
    else -> "${uiState.dueCount} cards to revise"
}
