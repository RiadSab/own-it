package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

/** Native controls also make the whole collection reachable by keyboard and accessibility services. */
@Composable
fun WheelControls(uiState: WheelUiState, onUiEvent: (WheelUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val count = uiState.cardCount
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Newest to oldest", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            if (uiState.dueCount > 0) {
                TextButton(onClick = { onUiEvent(WheelUiEvent.NextDue) }) { Text("Next due") }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { onUiEvent(WheelUiEvent.Select(uiState.selectedIndex - 1)) },
                enabled = count > 0 && uiState.selectedIndex > 0,
            ) { Text("Newer") }
            Text(
                text = if (count == 0) "No saved cards" else "${uiState.selectedIndex + 1} of $count",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onUiEvent(WheelUiEvent.Select(uiState.selectedIndex + 1)) },
                enabled = uiState.selectedIndex < count - 1,
            ) { Text("Older") }
        }
        if (count > 1) {
            Slider(
                value = uiState.selectedIndex.toFloat(),
                onValueChange = { onUiEvent(WheelUiEvent.Select(it.roundToInt(), animated = false)) },
                valueRange = 0f..(count - 1).coerceAtLeast(1).toFloat(),
                enabled = count > 1,
                modifier = Modifier.semantics { contentDescription = "Saved cards, newest to oldest" },
            )
        }
    }
}
