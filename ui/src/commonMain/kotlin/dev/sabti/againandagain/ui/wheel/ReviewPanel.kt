package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * The review of the card under the pointer: its question, then the saved answer on request, then the self-rating.
 * With nothing due, it says when the next review comes.
 */
@Composable
fun ReviewPanel(
    review: ReviewCard?,
    nextReviewLabel: String?,
    onUiEvent: (WheelUiEvent) -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
    isBrowsing: Boolean = false,
    browsedCard: BrowsedCard? = null,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isBrowsing) {
                if (browsedCard == null) {
                    Text("No saved cards yet.")
                    OutlinedButton(onClick = onAddCard) { Text("Add a card") }
                } else {
                    Text(
                        text = "Saved ${browsedCard.savedDate} · ${browsedCard.status}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Question(review = browsedCard.card, onUiEvent = onUiEvent, canReview = false)
                }
            } else if (review == null) {
                NothingDue(nextReviewLabel = nextReviewLabel, onAddCard = onAddCard)
            } else {
                Question(review = review, onUiEvent = onUiEvent)
            }
        }
    }
}

@Composable
private fun Question(review: ReviewCard, onUiEvent: (WheelUiEvent) -> Unit, canReview: Boolean = true) {
    Text(text = review.topic, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text(text = review.question, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("question"))
    if (!review.isAnswerShown) {
        Text(text = "Answer in your head first, then check.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { onUiEvent(WheelUiEvent.ShowAnswer) }) { Text("Show answer") }
    } else {
        HorizontalDivider()
        Text(text = review.answer, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("answer"))
        if (canReview) {
            Text(text = "Did you remember it?", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { onUiEvent(WheelUiEvent.Answer(remembered = true)) }) { Text("Remembered") }
                OutlinedButton(onClick = { onUiEvent(WheelUiEvent.Answer(remembered = false)) }) { Text("Forgot") }
            }
        }
    }
}

@Composable
private fun NothingDue(nextReviewLabel: String?, onAddCard: () -> Unit) {
    Text(text = "Nothing to revise now.", style = MaterialTheme.typography.titleMedium)
    Text(
        text = nextReviewLabel?.let { "Next review: $it." }
            ?: "The wheel is empty. Add a card, or ask your assistant a technical question.",
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedButton(onClick = onAddCard) { Text("Add a card") }
}
