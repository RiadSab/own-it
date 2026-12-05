package dev.sabti.againandagain.ui.chapter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sabti.againandagain.ui.theme.HintText

/** Names a new chapter and picks the cards it holds, above the wheel (D-078). */
@Composable
fun ChapterDialog(draft: ChapterDraft, onUiEvent: (ChapterUiEvent) -> Unit, modifier: Modifier = Modifier) {
    Dialog(
        onDismissRequest = { onUiEvent(ChapterUiEvent.Cancel) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier.padding(16.dp).widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 660.dp)
                .testTag("chapter-dialog"),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("New chapter", style = MaterialTheme.typography.headlineSmall)
                HintText("The cards leave the wheel and come back together as one item with one review.")
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { onUiEvent(ChapterUiEvent.TitleChanged(it)) },
                    label = { Text("Chapter name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("chapter-title"),
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    draft.cards.forEach { card ->
                        CandidateRow(card, onToggle = { onUiEvent(ChapterUiEvent.ToggleCard(card.cardId)) })
                    }
                }
                draft.problem?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onUiEvent(ChapterUiEvent.Create) }, enabled = !draft.isSaving) {
                        Text("Create chapter")
                    }
                    OutlinedButton(onClick = { onUiEvent(ChapterUiEvent.Cancel) }, enabled = !draft.isSaving) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(card: ChapterCandidate, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = card.isSelected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = 4.dp)
            .testTag("chapter-card-${card.cardId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = card.isSelected, onCheckedChange = null)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(card.topic, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(card.question, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
