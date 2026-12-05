package dev.sabti.againandagain.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** A new card is entered above the wheel and selected as soon as it is saved. */
@Composable
fun AddCardDialog(
    viewModel: CardEditorViewModel,
    onSaved: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.savedCardId) { state.savedCardId?.let(onSaved) }
    AddCardDialog(state, viewModel::onUiEvent, onDismiss, modifier)
}

/** Shared popup content for previews and tests. */
@Composable
fun AddCardDialog(
    uiState: CardEditorUiState,
    onUiEvent: (CardEditorUiEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Dialog(
        onDismissRequest = { if (!uiState.isSaving) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !uiState.isSaving,
            dismissOnClickOutside = !uiState.isSaving,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier.imePadding().padding(16.dp).widthIn(max = 560.dp).fillMaxWidth()
                .heightIn(max = 660.dp).testTag("add-card-dialog")
                .onPreviewKeyEvent { event ->
                    if (event.key == Key.Escape) {
                        if (event.type == KeyEventType.KeyUp && !uiState.isSaving) onDismiss()
                        true
                    } else {
                        false
                    }
                },
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("New card", style = MaterialTheme.typography.headlineSmall)
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CardEditorFields(uiState, onUiEvent)
                }
                CardEditorActions(uiState, onUiEvent, onDismiss)
            }
        }
    }
}
