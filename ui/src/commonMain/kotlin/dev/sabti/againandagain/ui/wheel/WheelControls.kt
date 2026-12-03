package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Native controls also make the whole collection reachable by keyboard and accessibility services. */
@Composable
fun WheelControls(uiState: WheelUiState, onUiEvent: (WheelUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val count = uiState.positionCount
    if (count < 2) return
    val index = uiState.selectedIndex
    val position = if (uiState.selectedCard == null) {
        "All caught up"
    } else {
        "${index + 1 - uiState.savedCardOffset} of ${uiState.cardCount}"
    }
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index > 1) {
            TextButton(onClick = { onUiEvent(WheelUiEvent.Select(index - 1)) }) { Text("Previous") }
        }
        Slider(
            value = index.toFloat(),
            onValueChange = { onUiEvent(WheelUiEvent.Select(it.roundToInt(), animated = false)) },
            valueRange = 0f..(count - 1).toFloat(),
            modifier = Modifier.weight(1f).semantics {
                contentDescription = "Wheel position, due cards then saved cards"
                stateDescription = position
            },
        )
        if (index < count - 1) {
            TextButton(onClick = { onUiEvent(WheelUiEvent.Select(index + 1)) }) { Text("Next") }
        }
        if (index > 0) {
            TextButton(onClick = { onUiEvent(WheelUiEvent.NextDue) }) {
                Text(if (uiState.dueCount > 0) "Next due" else "To start")
            }
        }
    }
}
