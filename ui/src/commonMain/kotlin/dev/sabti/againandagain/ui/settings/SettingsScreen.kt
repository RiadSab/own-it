package dev.sabti.againandagain.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.ui.text.joinDelayLabel
import dev.sabti.againandagain.ui.text.timeOfDayLabel
import dev.sabti.againandagain.ui.theme.HintText
import dev.sabti.againandagain.ui.theme.ScreenScaffold
import dev.sabti.againandagain.ui.theme.SectionCard

/**
 * The settings: the appearance, the delay before a new card joins the wheel, assistant apps and sync where the
 * platform has them, and the daily reminder where there is one.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPair: (() -> Unit)? = null,
    pairingLabel: String = "Pair a phone",
    onAssistantApps: (() -> Unit)? = null,
    appearance: Appearance = Appearance.DEFAULT,
    onSelectAppearance: ((Appearance) -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        onUiEvent = viewModel::onUiEvent,
        onBack = onBack,
        modifier = modifier,
        onPair = onPair,
        pairingLabel = pairingLabel,
        onAssistantApps = onAssistantApps,
        appearance = appearance,
        onSelectAppearance = onSelectAppearance,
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
    onAssistantApps: (() -> Unit)? = null,
    appearance: Appearance = Appearance.DEFAULT,
    onSelectAppearance: ((Appearance) -> Unit)? = null,
) {
    ScreenScaffold(title = "Settings", onBack = onBack, modifier = modifier) {
        onSelectAppearance?.let { SectionCard { AppearanceSection(selected = appearance, onSelect = it) } }
        SectionCard { JoinDelaySection(uiState = uiState, onUiEvent = onUiEvent) }
        onAssistantApps?.let {
            SectionCard {
                Text(text = "Assistant apps", style = MaterialTheme.typography.titleMedium)
                HintText("Let Claude, Codex or ChatGPT save what you learn and quiz you on it.")
                OutlinedButton(onClick = it) { Text("Connect assistant apps") }
            }
        }
        onPair?.let {
            SectionCard {
                Text(text = "Sync", style = MaterialTheme.typography.titleMedium)
                HintText("Keep the same cards and reviews on your phone and your computer over Wi-Fi.")
                OutlinedButton(onClick = it) { Text(pairingLabel) }
            }
        }
        uiState.reminder?.let { reminder ->
            SectionCard {
                ReminderSection(
                    reminder = reminder,
                    times = uiState.reminderTimes,
                    isPermissionDenied = uiState.isNotificationPermissionDenied,
                    onUiEvent = onUiEvent,
                )
            }
        }
    }
}

@Composable
private fun AppearanceSection(selected: Appearance, onSelect: (Appearance) -> Unit) {
    Text(text = "Appearance", style = MaterialTheme.typography.titleMedium)
    HintText("This choice applies to this device only.")
    Appearance.entries.forEach { appearance ->
        Row(
            modifier = Modifier
                .selectable(
                    selected = appearance == selected,
                    onClick = { onSelect(appearance) },
                    role = Role.RadioButton,
                )
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .testTag("appearance-${appearance.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = appearance == selected, onClick = null)
            Text(text = appearanceLabel(appearance), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

private fun appearanceLabel(appearance: Appearance): String = when (appearance) {
    Appearance.LIGHT -> "Light"
    Appearance.DARK -> "Dark"
    Appearance.SYSTEM -> "Same as the system"
}

@Composable
private fun JoinDelaySection(uiState: SettingsUiState, onUiEvent: (SettingsUiEvent) -> Unit) {
    Text(text = "A new card joins the wheel", style = MaterialTheme.typography.titleMedium)
    HintText(
        "Waiting a little before the first review gives you the chance to forget, so the review is worth it. " +
            "This delay applies to new cards saved on this device.",
    )
    uiState.options.forEach { delay ->
        Row(
            modifier = Modifier
                .selectable(
                    selected = delay == uiState.joinDelay,
                    onClick = { onUiEvent(SettingsUiEvent.SelectJoinDelay(delay)) },
                    role = Role.RadioButton,
                )
                .fillMaxWidth()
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
            HintText("One notification a day when cards are due. Nothing is shown on days with nothing to revise.")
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
        // The times wrap onto more lines, so that none hides off-screen on a phone.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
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
