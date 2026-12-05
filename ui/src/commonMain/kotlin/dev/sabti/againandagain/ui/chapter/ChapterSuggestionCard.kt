package dev.sabti.againandagain.ui.chapter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sabti.againandagain.ui.theme.HintText
import dev.sabti.againandagain.ui.theme.SectionCard

/** Proposes to revise several related cards as one chapter (D-078). */
@Composable
fun ChapterSuggestionCard(
    suggestion: ChapterSuggestionUi,
    onUiEvent: (ChapterUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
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
