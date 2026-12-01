package dev.sabti.againandagain.ui.wheel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The half-wheel (D-037): its center sits on the left edge, the pointer at the rightmost point, and each card
 * glides to its new slot when the wheel turns.
 */
@Composable
fun HalfWheel(slots: List<WheelSlot>, modifier: Modifier = Modifier, onSelectSlot: ((WheelSlot) -> Unit)? = null) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val pointer = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Thirteen slot heights fill the height, and the wheel leaves room on its right for a chip and the pointer.
        val spacing = minOf(
            MAX_SPACING.value,
            maxHeight.value / (2 * LAST_VISIBLE_POSITION + 1.5f),
            (maxWidth.value - MIN_CHIP_WIDTH.value / 2f - POINTER_ROOM.value) / (LAST_VISIBLE_POSITION + 0.5f),
        ).coerceAtLeast(MIN_SPACING.value).dp
        // The chips grow into the free width on the right of the wheel, so that topics are cut as little as possible.
        val chipWidth = (2 * (maxWidth.value - wheelRadius(spacing.value) - POINTER_ROOM.value))
            .coerceIn(MIN_CHIP_WIDTH.value, MAX_CHIP_WIDTH.value)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val radiusPx = wheelRadius(spacing.toPx())
            drawCircle(color = outline, radius = radiusPx, center = Offset(0f, centerY), style = Stroke(2.dp.toPx()))
            val tipX = radiusPx + (chipWidth / 2f + 6f).dp.toPx()
            val half = 8.dp.toPx()
            val arrow = Path().apply {
                moveTo(tipX, centerY)
                lineTo(tipX + 2 * half, centerY - half)
                lineTo(tipX + 2 * half, centerY + half)
                close()
            }
            drawPath(arrow, color = pointer)
        }
        slots.forEach { slot ->
            key(slot.key) {
                // A card that just appeared starts one slot further on, so it slides in from the left.
                val position = remember { Animatable(slot.position + 1f) }
                LaunchedEffect(slot.position) {
                    position.animateTo(slot.position.toFloat(), tween(durationMillis = TURN_MILLIS))
                }
                WheelChip(
                    slot = slot,
                    width = chipWidth.dp,
                    isCompact = spacing < TWO_LINE_SPACING,
                    onClick = onSelectSlot?.let { { it(slot) } },
                    modifier = Modifier
                        .centeredAt { centerY ->
                            slotCenter(position.value, spacing.toPx(), centerY)
                        }
                        .graphicsLayer { alpha = slotAlpha(position.value) },
                )
            }
        }
    }
}

@Composable
private fun WheelChip(
    slot: WheelSlot,
    width: Dp,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (slot.kind) {
        SlotKind.CURRENT -> colors.primaryContainer to colors.onPrimaryContainer

        SlotKind.DUE -> colors.secondaryContainer to colors.onSecondaryContainer

        SlotKind.UPCOMING, SlotKind.REMEMBERED, SlotKind.FORGOT, SlotKind.SAVED ->
            colors.surfaceVariant to
                colors.onSurfaceVariant
    }
    val dimmed = slot.kind != SlotKind.CURRENT && slot.kind != SlotKind.DUE && slot.kind != SlotKind.SAVED
    Surface(
        modifier = modifier
            .width(width)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .graphicsLayer { if (dimmed) alpha = DIMMED_ALPHA }
            .testTag("slot-${slot.position}"),
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = content,
        tonalElevation = if (slot.kind == SlotKind.CURRENT) 4.dp else 0.dp,
    ) {
        val weight = if (slot.kind == SlotKind.CURRENT) FontWeight.Bold else FontWeight.Normal
        if (isCompact) {
            // One line when the slots are close together, as on a phone.
            Text(
                text = "${slot.topic} · ${slot.label}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = weight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
        } else {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)) {
                Text(
                    text = slot.topic,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = weight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = slot.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

/** Places the element so that its center is at the point [center] returns, given the vertical middle of the parent. */
private fun Modifier.centeredAt(center: Density.(centerY: Float) -> Offset): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val point = center(constraints.maxHeight / 2f)
            placeable.place(
                x = (point.x - placeable.width / 2f).roundToInt(),
                y = (point.y - placeable.height / 2f).roundToInt(),
            )
        }
    }

private val MIN_CHIP_WIDTH = 168.dp
private val MAX_CHIP_WIDTH = 240.dp
private val MAX_SPACING = 50.dp
private val MIN_SPACING = 22.dp
private val POINTER_ROOM = 40.dp

// Below this spacing, two lines of text no longer fit between two slots.
private val TWO_LINE_SPACING = 44.dp
private const val TURN_MILLIS = 450
private const val DIMMED_ALPHA = 0.6f
