package dev.sabti.againandagain.ui.theme

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** How much attention a status asks for. */
enum class StatusTone { DUE, NEUTRAL }

/** A short status, such as "due now", in a rounded label: amber when it asks for a review, quiet otherwise. */
@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (tone == StatusTone.DUE) colors.tertiaryContainer else colors.surfaceContainerHigh,
        contentColor = if (tone == StatusTone.DUE) colors.onTertiaryContainer else colors.onSurfaceVariant,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
