package dev.sabti.againandagain.ui.wheel

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Reads and reviews the card under the wheel's pointer on the same panel. */
@Composable
fun ReviewPanel(
    selectedCard: SelectedCard?,
    onUiEvent: (WheelUiEvent) -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
    hasSavedCards: Boolean = false,
    nextReviewLabel: String? = null,
) {
    AnimatedContent(
        targetState = selectedCard,
        contentKey = { it?.card?.cardId },
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            (slideInVertically(tween(180)) { it / 12 } + fadeIn(tween(180))) togetherWith
                (slideOutVertically(tween(120)) { -it / 12 } + fadeOut(tween(120)))
        },
        label = "Selected wheel card",
    ) { selected ->
        OutlinedCard(modifier = Modifier.fillMaxWidth().animateContentSize(tween(220))) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        selected == null && hasSavedCards -> {
                            Text(
                                "All caught up",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.testTag("caught-up"),
                            )
                            Text(nextReviewLabel ?: "No more reviews scheduled.")
                            Text("Turn the wheel to revisit your saved cards.")
                        }

                        selected == null -> {
                            Text("Your wheel starts here.", style = MaterialTheme.typography.titleMedium)
                            Text("Add your first card to fill a slot, then turn the wheel to explore what you saved.")
                            OutlinedButton(onClick = onAddCard) { Text("Add a card") }
                        }

                        else -> {
                            Text(
                                text = selected.reviewStatus.ifBlank { selected.status },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Question(selected = selected, onUiEvent = onUiEvent)
                        }
                    }
                }
                if (selected?.canReview == true) GradeActions(selected, onUiEvent)
            }
        }
    }
}

@Composable
private fun Question(selected: SelectedCard, onUiEvent: (WheelUiEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val card = selected.card
        Text(text = card.topic, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(
            text = card.question,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("question"),
        )
        card.reading?.let { reading ->
            ReadingLink(reading = reading, onOpened = {
                onUiEvent(WheelUiEvent.ReadingOpened(card.cardId, reading.url))
            })
        }
        if (!selected.canReview) {
            Text(selected.readingHint, style = MaterialTheme.typography.bodySmall)
        }
        if (!card.isAnswerShown) {
            if (selected.canReview && !card.readingOpened) {
                val hint = if (card.reading == null) {
                    "Try answering, then reveal the answer."
                } else {
                    "Answer from memory, or open the reading and return to mark it revised."
                }
                Text(hint, style = MaterialTheme.typography.bodySmall)
            }
            if (!selected.canReview) {
                Button(onClick = { onUiEvent(WheelUiEvent.ShowAnswer(card.cardId)) }) { Text("Show answer") }
            }
        } else {
            HorizontalDivider()
            Text(text = card.answer, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("answer"))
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
            Text("Did you remember it?", style = MaterialTheme.typography.bodySmall)
        } else {
            Button(onClick = { onUiEvent(WheelUiEvent.ShowAnswer(card.cardId)) }) { Text("Show answer") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(enabled = card.isAnswerShown, onClick = {
                onUiEvent(WheelUiEvent.Answer(remembered = true, cardId = card.cardId))
            }) {
                Text("Remembered")
            }
            OutlinedButton(enabled = card.isAnswerShown, onClick = {
                onUiEvent(WheelUiEvent.Answer(remembered = false, cardId = card.cardId))
            }) {
                Text("Forgot")
            }
        }
    }
}
