package dev.sabti.againandagain.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.ui.text.joinDelayLabel
import kotlin.time.Duration

/** The settings: the delay before a new card joins the wheel. */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        onSelectJoinDelay = viewModel::selectJoinDelay,
        onBack = onBack,
        modifier = modifier,
    )
}

/** The settings for a given [uiState], used by previews and tests. */
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSelectJoinDelay: (Duration) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Text(text = "Settings", style = MaterialTheme.typography.headlineSmall)
        }
        Text(text = "A new card joins the wheel", style = MaterialTheme.typography.titleMedium)
        Text(
            text =
            "Waiting a little before the first review gives you the chance to forget, so the review is worth it. " +
                "Cards saved by your assistant use this delay too.",
            style = MaterialTheme.typography.bodySmall,
        )
        uiState.options.forEach { delay ->
            Row(
                modifier = Modifier
                    .selectable(
                        selected = delay == uiState.joinDelay,
                        onClick = { onSelectJoinDelay(delay) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 4.dp)
                    .testTag("delay-${delay.inWholeHours}h"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = delay == uiState.joinDelay, onClick = null)
                Text(text = joinDelayLabel(delay), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
