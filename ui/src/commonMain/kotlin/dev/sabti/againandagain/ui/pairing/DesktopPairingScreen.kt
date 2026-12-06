package dev.sabti.againandagain.ui.pairing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.ui.theme.HintText
import dev.sabti.againandagain.ui.theme.ScreenScaffold
import dev.sabti.againandagain.ui.theme.SectionCard
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import kotlin.math.floor

/** Opens pairing while this screen is visible, and closes the typed-code window on exit. */
@Composable
fun DesktopPairingScreen(viewModel: DesktopPairingViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        try {
            viewModel.open()
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { viewModel.close() }
        }
    }
    DesktopPairingScreen(uiState, viewModel::onUiEvent, onBack, modifier)
}

/** Pairing screen for a given state, also used by previews and tests. */
@Composable
fun DesktopPairingScreen(
    uiState: DesktopPairingUiState,
    onUiEvent: (DesktopPairingUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(title = "Pair a phone", onBack = onBack, modifier = modifier) {
        if (uiState.offersRelay) {
            Text("Allow sync through the internet")
            Switch(
                checked = uiState.relayEnabled,
                onCheckedChange = { onUiEvent(DesktopPairingUiEvent.EnableRelay(it)) },
                modifier = Modifier.semantics { contentDescription = "Allow sync through the internet" },
            )
            HintText(
                "When Wi-Fi cannot connect the devices, an encrypted relay forwards the sync. Keep both apps open.",
            )
        } else {
            HintText("Keep this app open. Connect the phone and computer to the same Wi-Fi.")
        }
        when {
            uiState.isStarting -> Text("Starting sync…")

            uiState.problem != null -> Text(uiState.problem)

            uiState.addresses.isEmpty() && uiState.qrCode == null -> Text(
                "No local address found. Connect to Wi-Fi and reopen the app.",
            )

            else -> SectionCard {
                Text("On the phone, open Settings → Pair a computer and scan this code.")
                uiState.qrCode?.let { PairingQr(it, Modifier.padding(vertical = 8.dp)) }
                if (uiState.relayEnabled && uiState.addresses.isNotEmpty()) {
                    OutlinedButton(onClick = { onUiEvent(DesktopPairingUiEvent.ToggleLanCode) }) {
                        Text(if (uiState.showingLanCode) "Show relay-capable code" else "Show Wi-Fi-only code")
                    }
                }
                if (uiState.addresses.isNotEmpty()) {
                    TypedCode(uiState, onUiEvent)
                }
            }
        }
        if (uiState.relayEnabled) {
            OutlinedButton(onClick = { onUiEvent(DesktopPairingUiEvent.ResetRelayPairing) }) {
                Text("Reset relay pairing")
            }
            HintText("After a reset, scan a new QR code to use the relay again.")
        }
    }
}

@Composable
private fun TypedCode(uiState: DesktopPairingUiState, onUiEvent: (DesktopPairingUiEvent) -> Unit) {
    Text("Or type one of these addresses and the code on the phone:")
    SelectionContainer { Column { uiState.addresses.forEach { Text(it) } } }
    SelectionContainer {
        Text(
            uiState.code,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 4.sp,
        )
    }
    HintText(
        if (uiState.isCodeUsed) {
            "Phone paired. The typed code has been used."
        } else {
            "The typed code works once and expires after 5 minutes."
        },
    )
    OutlinedButton(onClick = { onUiEvent(DesktopPairingUiEvent.RenewCode) }) { Text("New code") }
}

@Composable
private fun PairingQr(code: QrCode, modifier: Modifier = Modifier) {
    // The code stays black on white in the dark theme too, which every scanner reads.
    Canvas(
        modifier.size(240.dp).clip(MaterialTheme.shapes.small).background(Color.White).semantics {
            contentDescription =
                "Pairing QR code"
        },
    ) {
        val cell = floor(size.minDimension / code.rows.size)
        val start = (size.minDimension - cell * code.rows.size) / 2
        code.rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, dark ->
                if (dark) drawRect(Color.Black, Offset(start + x * cell, start + y * cell), Size(cell, cell))
            }
        }
    }
}
