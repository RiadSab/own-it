package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Switches between the review queue and saved-card browsing without changing the app's theme. */
@Composable
fun WheelModeControls(uiState: WheelUiState, onUiEvent: (WheelUiEvent) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = uiState.mode == WheelMode.REVIEW,
            onClick = { onUiEvent(WheelUiEvent.ChangeMode(WheelMode.REVIEW)) },
            enabled = !uiState.isLoading,
            label = { Text("Review") },
        )
        FilterChip(
            selected = uiState.mode == WheelMode.BROWSE,
            onClick = { onUiEvent(WheelUiEvent.ChangeMode(WheelMode.BROWSE)) },
            enabled = !uiState.isLoading,
            label = { Text("Browse") },
        )
    }
}

/** Native controls also make the whole collection reachable by keyboard and accessibility services. */
@Composable
fun WheelBrowseControls(uiState: WheelUiState, onUiEvent: (WheelUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val count = uiState.cardCount
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(text = "Drag or scroll · newest to oldest", style = MaterialTheme.typography.bodySmall)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { onUiEvent(WheelUiEvent.BrowseTo(uiState.browseIndex - 1)) },
                enabled = count > 0 && uiState.browseIndex > 0,
            ) { Text("Newer") }
            Text(
                text = if (count == 0) "No saved cards" else "${uiState.browseIndex + 1} of $count",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onUiEvent(WheelUiEvent.BrowseTo(uiState.browseIndex + 1)) },
                enabled = uiState.browseIndex < count - 1,
            ) { Text("Older") }
        }
        Slider(
            value = uiState.browseIndex.toFloat(),
            onValueChange = { onUiEvent(WheelUiEvent.BrowseTo(it.roundToInt(), animated = false)) },
            valueRange = 0f..(count - 1).coerceAtLeast(1).toFloat(),
            enabled = count > 1,
            modifier = Modifier.semantics { contentDescription = "Saved cards, newest to oldest" },
        )
    }
}
