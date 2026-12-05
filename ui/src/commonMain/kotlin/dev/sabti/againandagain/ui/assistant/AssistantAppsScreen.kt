package dev.sabti.againandagain.ui.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.assistant.connect.ConnectionStatus
import dev.sabti.againandagain.ui.theme.HintText
import dev.sabti.againandagain.ui.theme.ScreenScaffold
import dev.sabti.againandagain.ui.theme.SectionCard
import dev.sabti.againandagain.ui.theme.StatusPill
import dev.sabti.againandagain.ui.theme.StatusTone

/** Connects Claude Desktop, Claude Code, Codex and the ChatGPT desktop app to the wheel (D-084). */
@Composable
fun AssistantAppsScreen(viewModel: AssistantAppsViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AssistantAppsScreen(uiState = uiState, onUiEvent = viewModel::onUiEvent, onBack = onBack, modifier = modifier)
}

/** The assistant apps for a given [uiState], used by previews and tests. */
@Composable
fun AssistantAppsScreen(
    uiState: AssistantAppsUiState,
    onUiEvent: (AssistantAppsUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(title = "Assistant apps", onBack = onBack, modifier = modifier) {
        HintText(
            "Connect an assistant so it saves what you learn as cards and asks you to answer first when you ask " +
                "again. The assistant starts the wheel on this computer; your cards stay here.",
        )
        if (uiState.isLoading) Text("Loading…")
        uiState.rows.forEach { row ->
            SectionCard(modifier = Modifier.testTag("assistant-${row.app.name}")) {
                AssistantAppRowContent(row = row, isBusy = uiState.busyApp == row.app, onUiEvent = onUiEvent)
            }
        }
        SectionCard {
            Text(text = "Other assistant apps", style = MaterialTheme.typography.titleMedium)
            HintText("Any app that starts local MCP servers can use this setup. Copy it into the app's MCP settings.")
            SelectionContainer {
                Text(
                    text = uiState.manualSetup,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.testTag("manual-setup"),
                )
            }
        }
    }
}

@Composable
private fun AssistantAppRowContent(
    row: AssistantAppRow,
    isBusy: Boolean,
    onUiEvent: (AssistantAppsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = row.app.label,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            StatusPill(
                text = statusLabel(row.status),
                tone = if (row.status == ConnectionStatus.CONNECTED) StatusTone.DUE else StatusTone.NEUTRAL,
            )
        }
        statusHint(row)?.let { HintText(it) }
        if (row.canConnect) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (row.status) {
                    ConnectionStatus.NOT_CONNECTED -> Button(
                        onClick = { onUiEvent(AssistantAppsUiEvent.Connect(row.app)) },
                        enabled = !isBusy,
                    ) { Text("Connect") }

                    ConnectionStatus.OUTDATED -> {
                        Button(
                            onClick = { onUiEvent(AssistantAppsUiEvent.Connect(row.app)) },
                            enabled = !isBusy,
                        ) { Text("Update") }
                        DisconnectButton(row = row, isBusy = isBusy, onUiEvent = onUiEvent)
                    }

                    ConnectionStatus.CONNECTED -> DisconnectButton(row = row, isBusy = isBusy, onUiEvent = onUiEvent)

                    ConnectionStatus.APP_NOT_FOUND -> Unit
                }
            }
        }
        row.message?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun DisconnectButton(
    row: AssistantAppRow,
    isBusy: Boolean,
    onUiEvent: (AssistantAppsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = { onUiEvent(AssistantAppsUiEvent.Disconnect(row.app)) },
        enabled = !isBusy,
        modifier = modifier,
    ) { Text("Disconnect") }
}

private fun statusLabel(status: ConnectionStatus): String = when (status) {
    ConnectionStatus.APP_NOT_FOUND -> "not found"
    ConnectionStatus.NOT_CONNECTED -> "not connected"
    ConnectionStatus.CONNECTED -> "connected"
    ConnectionStatus.OUTDATED -> "needs update"
}

private fun statusHint(row: AssistantAppRow): String? = when {
    row.status == ConnectionStatus.OUTDATED ->
        "It starts the wheel from an older copy of this app. Update it so it starts this one."

    row.status == ConnectionStatus.APP_NOT_FOUND -> "Not found on this computer. Install it, or use the setup below."

    !row.canConnect -> "The claude command wasn't found, so it can't be changed from here. Use the setup below."

    else -> null
}
