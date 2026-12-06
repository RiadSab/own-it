package dev.sabti.againandagain.ui.wheel

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sabti.againandagain.ui.theme.HintText
import dev.sabti.againandagain.ui.theme.StatusPill
import dev.sabti.againandagain.ui.theme.StatusTone

/**
 * Reads and reviews the card under the wheel's pointer on the same panel.
 *
 * @param scrollsInside scrolls a long card inside the panel, as on the desktop. On a phone the area under the wheel
 *   scrolls instead, so the panel takes its full height (D-098).
 */
@Composable
fun ReviewPanel(
    selectedCard: SelectedCard?,
    onUiEvent: (WheelUiEvent) -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
    hasSavedCards: Boolean = false,
    nextReviewLabel: String? = null,
    scrollsInside: Boolean = true,
) {
    AnimatedContent(
        targetState = selectedCard,
        contentKey = { it?.card?.cardId },
        modifier = modifier.widthIn(max = MAX_PANEL_WIDTH).fillMaxWidth(),
        transitionSpec = {
            (slideInVertically(tween(180)) { it / 12 } + fadeIn(tween(180))) togetherWith
                (slideOutVertically(tween(120)) { -it / 12 } + fadeOut(tween(120)))
        },
        label = "Selected wheel card",
    ) { selected ->
        Card(
            modifier = Modifier.fillMaxWidth().animateContentSize(tween(220)),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = if (scrollsInside) {
                        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    },
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        selected == null && hasSavedCards -> {
                            Text(
                                "All caught up",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("caught-up"),
                            )
                            StatusPill(nextReviewLabel ?: "No more reviews scheduled.", StatusTone.NEUTRAL)
                            Text(
                                "Turn the wheel to revisit your saved cards.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        selected == null -> {
                            Text(
                                "Your wheel starts here.",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "Add your first card to fill a slot, then turn the wheel to explore what you saved.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            // The buttons wrap onto two lines on a narrow phone.
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(onClick = onAddCard) { Text("Add a card") }
                                OutlinedButton(
                                    onClick = { onUiEvent(WheelUiEvent.AddSampleCards) },
                                    modifier = Modifier.testTag("sample-cards"),
                                ) { Text("Try sample cards") }
                            }
                            HintText("Three sample cards, one due now. Delete them from All cards when you are done.")
                        }

                        else -> {
                            StatusPill(
                                text = selected.reviewStatus.ifBlank { selected.status },
                                tone = if (selected.canReview) StatusTone.DUE else StatusTone.NEUTRAL,
                            )
                            Question(selected = selected, onUiEvent = onUiEvent)
                        }
                    }
                }
                if (selected?.canReview == true) {
                    val grades = remember { BringIntoViewRequester() }
                    GradeActions(selected, onUiEvent, Modifier.bringIntoViewRequester(grades))
                    // When the answer opens on a phone, the grades scroll into view after the answer is laid out.
                    if (!scrollsInside) {
                        LaunchedEffect(selected.card.cardId, selected.card.isAnswerShown) {
                            if (selected.card.isAnswerShown) {
                                withFrameNanos { }
                                grades.bringIntoView()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Question(selected: SelectedCard, onUiEvent: (WheelUiEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val card = selected.card
        Text(text = card.topic, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (card.parts.isNotEmpty()) {
            ChapterQuestions(card)
        } else {
            Text(
                text = card.question,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("question"),
            )
        }
        card.reading?.let { reading ->
            ReadingLink(reading = reading, onOpened = {
                onUiEvent(WheelUiEvent.ReadingOpened(card.cardId, reading.url))
            })
        }
        if (!selected.canReview) {
            HintText(selected.readingHint)
        }
        if (!card.isAnswerShown) {
            if (selected.canReview && !card.readingOpened) {
                val hint = if (card.parts.isNotEmpty()) {
                    "Answer each question, then reveal the answers."
                } else if (card.reading == null) {
                    "Try answering, then reveal the answer."
                } else {
                    "Answer from memory, or open the reading and return to mark it revised."
                }
                HintText(hint)
            }
            if (!selected.canReview) {
                Button(onClick = { onUiEvent(WheelUiEvent.ShowAnswer(card.cardId)) }) { Text("Show answer") }
            }
        } else if (card.parts.isEmpty()) {
            AnswerBox(card.answer, Modifier.testTag("answer"))
        }
    }
}

@Composable
private fun GradeActions(selected: SelectedCard, onUiEvent: (WheelUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val card = selected.card
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (card.readingOpened && card.reading != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onUiEvent(WheelUiEvent.MarkRevised(card.cardId, card.reading.url)) }) {
                    Text("Mark revised")
                }
                TextButton(
                    onClick = { onUiEvent(WheelUiEvent.ShowAnswer(card.cardId)) },
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) { Text("Show answer") }
            }
            return@Column
        }
        if (card.isAnswerShown) {
            HintText("Did you remember it?")
        } else {
            Button(onClick = { onUiEvent(WheelUiEvent.ShowAnswer(card.cardId)) }) { Text("Show answer") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            // Narrow padding keeps "Remembered" on one line on a 360 dp phone.
            Button(
                modifier = Modifier.weight(1f),
                enabled = card.isAnswerShown,
                contentPadding = GRADE_PADDING,
                onClick = { onUiEvent(WheelUiEvent.Answer(remembered = true, cardId = card.cardId)) },
            ) {
                Text("Remembered", maxLines = 1)
            }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = card.isAnswerShown,
                contentPadding = GRADE_PADDING,
                onClick = { onUiEvent(WheelUiEvent.Answer(remembered = false, cardId = card.cardId)) },
            ) {
                Text("Forgot", maxLines = 1)
            }
        }
    }
}

// A chapter asks all its questions together; revealing shows each answer under its question (D-078).
@Composable
private fun ChapterQuestions(card: ReviewCard, modifier: Modifier = Modifier) {
    Column(modifier = modifier.testTag("question"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Chapter · ${card.parts.size} questions",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        card.parts.forEachIndexed { index, part ->
            Text(text = "${index + 1}. ${part.question}", style = MaterialTheme.typography.titleMedium)
            if (card.isAnswerShown) AnswerBox(part.answer, Modifier.testTag("answer-$index"))
        }
    }
}

@Composable
private fun AnswerBox(answer: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = answer, style = MaterialTheme.typography.bodyLarge, modifier = modifier.padding(16.dp))
    }
}

private val MAX_PANEL_WIDTH = 560.dp

private val GRADE_PADDING = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
