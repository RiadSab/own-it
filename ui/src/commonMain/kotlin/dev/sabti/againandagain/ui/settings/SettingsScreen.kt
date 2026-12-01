package dev.sabti.againandagain.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.ui.text.joinDelayLabel
import dev.sabti.againandagain.ui.text.timeOfDayLabel

/** The settings: the delay before a new card joins the wheel, and the daily reminder where there is one. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPair: (() -> Unit)? = null,
    pairingLabel: String = "Pair a phone",
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        onUiEvent = viewModel::onUiEvent,
        onBack = onBack,
        modifier = modifier,
        onPair = onPair,
        pairingLabel = pairingLabel,
    )
}

/** The settings for a given [uiState], used by previews and tests. */
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onUiEvent: (SettingsUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPair: (() -> Unit)? = null,
    pairingLabel: String = "Pair a phone",
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Text(text = "Settings", style = MaterialTheme.typography.headlineSmall)
        }
        JoinDelaySection(uiState = uiState, onUiEvent = onUiEvent)
        onPair?.let {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            TextButton(onClick = it) { Text(pairingLabel) }
        }
        uiState.reminder?.let { reminder ->
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            ReminderSection(
                reminder = reminder,
                times = uiState.reminderTimes,
                isPermissionDenied = uiState.isNotificationPermissionDenied,
                onUiEvent = onUiEvent,
            )
        }
    }
}

@Composable
private fun JoinDelaySection(uiState: SettingsUiState, onUiEvent: (SettingsUiEvent) -> Unit) {
    Text(text = "A new card joins the wheel", style = MaterialTheme.typography.titleMedium)
    Text(
        text = "Waiting a little before the first review gives you the chance to forget, so the review is worth it. " +
            "This delay applies to new cards saved on this device.",
        style = MaterialTheme.typography.bodySmall,
    )
    uiState.options.forEach { delay ->
        Row(
            modifier = Modifier
                .selectable(
                    selected = delay == uiState.joinDelay,
                    onClick = { onUiEvent(SettingsUiEvent.SelectJoinDelay(delay)) },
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

@Composable
private fun ReminderSection(
    reminder: ReminderSettings,
    times: List<Int>,
    isPermissionDenied: Boolean,
    onUiEvent: (SettingsUiEvent) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Daily reminder", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "One notification a day when cards are due. Nothing is shown on days with nothing to revise.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(
            checked = reminder.isEnabled,
            onCheckedChange = { onUiEvent(SettingsUiEvent.SetReminderEnabled(it)) },
            modifier = Modifier.testTag("reminder-switch"),
        )
    }
    if (isPermissionDenied) {
        Text(
            text = "Notifications are turned off for this app. Allow them in the system settings to get reminders.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (reminder.isEnabled) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            times.forEach { minute ->
                FilterChip(
                    selected = minute == reminder.minuteOfDay,
                    onClick = { onUiEvent(SettingsUiEvent.SelectReminderTime(minute)) },
                    label = { Text(timeOfDayLabel(minute)) },
                )
            }
        }
    }
}
