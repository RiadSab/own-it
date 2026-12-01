package dev.sabti.againandagain.ui.pairing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

/** Uses the current activity's scanner, so a rotation never leaves the view model holding the old activity. */
@Composable
fun PhonePairingScreen(
    viewModel: PhonePairingViewModel,
    scanner: QrScanner?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isScanning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    PhonePairingScreen(state.copy(isBusy = state.isBusy || isScanning), onUiEvent = { event ->
        if (event == PhonePairingUiEvent.Scan && scanner != null) {
            scope.launch {
                isScanning = true
                try {
                    scanner.scan()?.let(viewModel::onScanned)
                } finally {
                    isScanning = false
                }
            }
        } else {
            viewModel.onUiEvent(event)
        }
    }, onBack = onBack, canScan = scanner != null, modifier = modifier)
}

/** Typed pairing always works without a camera; QR scanning is an additional platform action. */
@Composable
fun PhonePairingScreen(
    uiState: PhonePairingUiState,
    onUiEvent: (PhonePairingUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canScan: Boolean = true,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row {
            TextButton(onClick = onBack) { Text("Back") }
            Text("Pair a computer", style = MaterialTheme.typography.headlineSmall)
        }
        Text("On the computer, open Settings → Pair a phone. Keep both apps open on the same Wi-Fi.")
        if (canScan) {
            Button(onClick = { onUiEvent(PhonePairingUiEvent.Scan) }, enabled = !uiState.isBusy) {
                Text("Scan QR code")
            }
        }
        Text("Or type the address and 8-character code shown on the computer.")
        OutlinedTextField(
            uiState.address,
            { onUiEvent(PhonePairingUiEvent.AddressChanged(it)) },
            label = { Text("Computer address") },
            singleLine = true,
            enabled = !uiState.isBusy,
            modifier = Modifier.fillMaxWidth().testTag("pairing-address"),
        )
        OutlinedTextField(
            uiState.code,
            {
                onUiEvent(PhonePairingUiEvent.CodeChanged(it))
            },
            label = { Text("Pairing code") },
            singleLine = true,
            enabled = !uiState.isBusy,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("pairing-code"),
        )
        Button(
            onClick = { onUiEvent(PhonePairingUiEvent.Pair) },
            enabled =
            !uiState.isBusy && uiState.address.isNotBlank() && uiState.code.length == 8,
        ) {
            Text(if (uiState.isBusy) "Pairing…" else "Pair")
        }
        uiState.message?.let { Text(it) }
    }
}
