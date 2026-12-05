package dev.sabti.againandagain.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.ui.text.problemText

/** Adds a card, or edits and deletes one; [onClose] is called once the work is done or the user goes back. */
@Composable
fun CardEditorScreen(viewModel: CardEditorViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onClose() }
    CardEditorScreen(uiState = uiState, onUiEvent = viewModel::onUiEvent, onBack = onClose, modifier = modifier)
}

/** The card editor for a given [uiState], used by previews and tests. */
@Composable
fun CardEditorScreen(
    uiState: CardEditorUiState,
    onUiEvent: (CardEditorUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = when {
                    uiState.cardId == null -> "New card"
                    uiState.isChapter -> "Edit chapter"
                    else -> "Edit card"
                },
                style = MaterialTheme.typography.headlineSmall,
            )
            when {
                uiState.isNotFound -> {
                    Text("This card no longer exists.")
                    OutlinedButton(onClick = onBack) { Text("Back") }
                }

                uiState.isLoading -> Text("Loading…")

                uiState.isChapter -> ChapterEditor(uiState = uiState, onUiEvent = onUiEvent, onBack = onBack)

                else -> {
                    CardEditorFields(uiState = uiState, onUiEvent = onUiEvent)
                    CardEditorActions(uiState = uiState, onUiEvent = onUiEvent, onBack = onBack)
                }
            }
        }
    }
    if (uiState.isDeleteConfirmationShown) {
        AlertDialog(
            onDismissRequest = { onUiEvent(CardEditorUiEvent.CancelDelete) },
            title = { Text(if (uiState.isChapter) "Delete this chapter?" else "Delete this card?") },
            text = {
                Text(
                    if (uiState.isChapter) {
                        val count = uiState.chapterQuestions.orEmpty().size
                        "The chapter and its $count cards are removed, with their review history. " +
                            "This cannot be undone. To keep the cards, split the chapter instead."
                    } else {
                        "The card and its review history are removed. This cannot be undone."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { onUiEvent(CardEditorUiEvent.ConfirmDelete) }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { onUiEvent(CardEditorUiEvent.CancelDelete) }) { Text("Keep") }
            },
        )
    }
}

// A chapter keeps its cards' texts; the editor renames it, splits it back into its cards, or deletes it (D-078).
@Composable
private fun ChapterEditor(uiState: CardEditorUiState, onUiEvent: (CardEditorUiEvent) -> Unit, onBack: () -> Unit) {
    EditorField(
        label = "Chapter name",
        value = uiState.topic,
        problem = NewCardProblem.BLANK_TOPIC.takeIf { it in uiState.problems },
        onValueChange = { onUiEvent(CardEditorUiEvent.TopicChanged(it)) },
        tag = "topic",
    )
    Text("Questions in this chapter", style = MaterialTheme.typography.titleMedium)
    uiState.chapterQuestions.orEmpty().forEachIndexed { index, question -> Text("${index + 1}. $question") }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Button(onClick = { onUiEvent(CardEditorUiEvent.Save) }, enabled = !uiState.isSaving) { Text("Save") }
        OutlinedButton(onClick = onBack, enabled = !uiState.isSaving) { Text("Cancel") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { onUiEvent(CardEditorUiEvent.Split) }) { Text("Split into cards") }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(
            onClick = { onUiEvent(CardEditorUiEvent.Delete) },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text("Delete chapter") }
    }
}

@Composable
internal fun CardEditorFields(
    uiState: CardEditorUiState,
    onUiEvent: (CardEditorUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorField(
            label = "Topic",
            value = uiState.topic,
            problem = NewCardProblem.BLANK_TOPIC.takeIf { it in uiState.problems },
            onValueChange = { onUiEvent(CardEditorUiEvent.TopicChanged(it)) },
            tag = "topic",
        )
        EditorField(
            label = "Question",
            value = uiState.question,
            problem = NewCardProblem.BLANK_QUESTION.takeIf { it in uiState.problems },
            onValueChange = { onUiEvent(CardEditorUiEvent.QuestionChanged(it)) },
            tag = "question",
            minLines = 2,
        )
        EditorField(
            label = "Answer",
            value = uiState.answer,
            problem = NewCardProblem.BLANK_ANSWER.takeIf { it in uiState.problems },
            onValueChange = { onUiEvent(CardEditorUiEvent.AnswerChanged(it)) },
            tag = "answer",
            minLines = 3,
        )
        EditorField(
            label = "Link (optional)",
            value = uiState.sourceUrl,
            problem = NewCardProblem.BLANK_SOURCE_URL.takeIf { it in uiState.problems },
            onValueChange = { onUiEvent(CardEditorUiEvent.SourceUrlChanged(it)) },
            tag = "source",
        )
    }
}

@Composable
internal fun CardEditorActions(
    uiState: CardEditorUiState,
    onUiEvent: (CardEditorUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        Button(onClick = { onUiEvent(CardEditorUiEvent.Save) }, enabled = !uiState.isSaving) { Text("Save") }
        OutlinedButton(onClick = onBack, enabled = !uiState.isSaving) { Text("Cancel") }
        Spacer(modifier = Modifier.weight(1f))
        if (uiState.cardId != null) {
            TextButton(
                onClick = { onUiEvent(CardEditorUiEvent.Delete) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Delete card") }
        }
    }
}

@Composable
private fun EditorField(
    label: String,
    value: String,
    problem: NewCardProblem?,
    onValueChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = problem != null,
        supportingText = problem?.let { { Text(problemText(it)) } },
        minLines = minLines,
        modifier = modifier.fillMaxWidth().testTag(tag),
    )
}
