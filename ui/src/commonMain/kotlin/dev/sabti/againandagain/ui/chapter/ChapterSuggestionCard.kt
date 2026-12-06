package dev.sabti.againandagain.ui.chapter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sabti.againandagain.ui.theme.HintText
import dev.sabti.againandagain.ui.theme.SectionCard

/**
 * Proposes to revise several related cards as one chapter (D-078). On a phone it is a single row, so the card under
 * review keeps the room it needs (D-098).
 *
 * @param isCompact shows the one-row form, for narrow screens.
 */
@Composable
fun ChapterSuggestionCard(
    suggestion: ChapterSuggestionUi,
    onUiEvent: (ChapterUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
) {
    if (isCompact) {
        CompactSuggestion(suggestion, onUiEvent, modifier)
        return
    }
    SectionCard(modifier = modifier.testTag("chapter-suggestion")) {
        Text("Make a chapter?", style = MaterialTheme.typography.titleMedium)
        Text("${suggestion.cardCount} cards about “${suggestion.title}” could be revised together as one item.")
        if (suggestion.isFromAssistant) HintText("Suggested by your assistant.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { onUiEvent(ChapterUiEvent.Review) }) { Text("Review chapter") }
            TextButton(onClick = { onUiEvent(ChapterUiEvent.Dismiss) }) { Text("Not now") }
        }
    }
}

@Composable
private fun CompactSuggestion(
    suggestion: ChapterSuggestionUi,
    onUiEvent: (ChapterUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("chapter-suggestion"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Make a chapter of ${suggestion.cardCount} cards?",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            TextButton(onClick = { onUiEvent(ChapterUiEvent.Review) }) { Text("Review") }
            TextButton(onClick = { onUiEvent(ChapterUiEvent.Dismiss) }) { Text("Not now") }
        }
    }
}
