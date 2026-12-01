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
    AnimatedContent(
        targetState = WheelPanelState(review, nextReviewLabel, isBrowsing, browsedCard),
        contentKey = { it.key },
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            (slideInVertically(tween(180)) { it / 12 } + fadeIn(tween(180))) togetherWith
                (slideOutVertically(tween(120)) { -it / 12 } + fadeOut(tween(120)))
        },
        label = "Selected wheel card",
    ) { panel ->
        OutlinedCard(modifier = Modifier.fillMaxWidth().animateContentSize(tween(220))) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (panel.isBrowsing) {
                    val saved = panel.browsedCard
                    if (saved == null) {
                        Text("No saved cards yet.")
                        OutlinedButton(onClick = onAddCard) { Text("Add a card") }
                    } else {
                        Text(
                            text = "Saved ${saved.savedDate} · ${saved.status}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Question(review = saved.card, onUiEvent = onUiEvent, canReview = false)
                    }
                } else if (panel.review == null) {
                    NothingDue(nextReviewLabel = panel.nextReviewLabel, onAddCard = onAddCard)
                } else {
                    Question(review = panel.review, onUiEvent = onUiEvent)
                }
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
        Button(onClick = {
            onUiEvent(WheelUiEvent.ShowAnswer(review.cardId, if (canReview) WheelMode.REVIEW else WheelMode.BROWSE))
        }) { Text("Show answer") }
    } else {
        HorizontalDivider()
        Text(text = review.answer, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("answer"))
        if (canReview) {
            Text(text = "Did you remember it?", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { onUiEvent(WheelUiEvent.Answer(remembered = true, cardId = review.cardId)) }) {
                    Text("Remembered")
                }
                OutlinedButton(onClick = {
                    onUiEvent(WheelUiEvent.Answer(remembered = false, cardId = review.cardId))
                }) {
                    Text("Forgot")
                }
            }
        }
    }
}

private data class WheelPanelState(
    val review: ReviewCard?,
    val nextReviewLabel: String?,
    val isBrowsing: Boolean,
    val browsedCard: BrowsedCard?,
) {
    val key: Pair<Boolean, String?> get() = isBrowsing to if (isBrowsing) browsedCard?.card?.cardId else review?.cardId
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
