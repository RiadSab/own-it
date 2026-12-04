package dev.sabti.againandagain.ui.wheel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The half-wheel (D-037): its center sits on the left edge, the pointer at the rightmost point, and each card
 * glides to its new slot when the wheel turns.
 */
@Composable
internal fun HalfWheel(
    slots: List<WheelSlot>,
    modifier: Modifier = Modifier,
    onSelectSlot: ((WheelSlot) -> Unit)? = null,
    motion: WheelMotionState? = null,
    selectedIndex: Int = 0,
) {
    val pointer = MaterialTheme.colorScheme.tertiary
    val fling = rememberWheelFlingBehavior()
    val movement = if (motion == null) {
        Modifier
    } else {
        Modifier
            .scrollable(state = motion.scrollableState, orientation = Orientation.Vertical, flingBehavior = fling)
            // scrollable deliberately excludes mouse dragging. draggable shares its same mutation lock.
            .draggable(
                state = motion,
                orientation = Orientation.Vertical,
                startDragImmediately = motion.scrollableState.isScrollInProgress,
                onDragStopped = { velocity -> motion.fling(velocity, fling) },
            )
            .semantics { contentDescription = "Saved card wheel. Drag or scroll to browse." }
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds().then(movement).testTag("wheel")) {
        // Thirteen slot heights fill the height, and the wheel leaves room on its right for a chip and the pointer.
        val spacing = minOf(
            MAX_SPACING.value,
            maxHeight.value / (2 * LAST_VISIBLE_POSITION + 1.5f),
            (maxWidth.value - MIN_CHIP_WIDTH.value / 2f - POINTER_ROOM.value) / (LAST_VISIBLE_POSITION + 0.5f),
        ).coerceAtLeast(MIN_SPACING.value).dp
        // The chips grow into the free width on the right of the wheel, so that topics are cut as little as possible,
        // and on a large window they grow with the wheel (D-075).
        val scale = spacing / BASE_SPACING
        val chipWidth = (2 * (maxWidth.value - wheelRadius(spacing.value) - POINTER_ROOM.value))
            .coerceIn(MIN_CHIP_WIDTH.value, MAX_CHIP_WIDTH.value * scale.coerceAtLeast(1f))
        val density = LocalDensity.current
        SideEffect { motion?.spacingPx = with(density) { spacing.toPx() } }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val radiusPx = wheelRadius(spacing.toPx())
            val tipX = radiusPx + (chipWidth / 2f + 6f).dp.toPx()
            val half = 8.dp.toPx() * scale.coerceAtLeast(1f)
            val arrow = Path().apply {
                moveTo(tipX, centerY)
                lineTo(tipX + 2 * half, centerY - half)
                lineTo(tipX + 2 * half, centerY + half)
                close()
            }
            drawPath(arrow, color = pointer)
        }
        val offset = { selectedIndex - (motion?.position ?: selectedIndex.toFloat()) }
        // Empty slots form the wheel itself. They carry no card data or review action.
        val filled = slots.map { it.position }.toSet()
        (-LAST_VISIBLE_POSITION - 1..LAST_VISIBLE_POSITION + 1).filterNot { it in filled }.forEach { position ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .centeredAt { centerY -> slotCenter(position + offset(), spacing.toPx(), centerY) }
                    .graphicsLayer { alpha = slotAlpha(position + offset()) }
                    .width(chipWidth.dp)
                    .height(spacing - 6.dp)
                    .testTag("empty-slot-$position"),
            ) { Box(Modifier.fillMaxSize()) }
        }
        slots.forEach { slot ->
            key(slot.key) {
                // A completed card moves behind the due cards even when the pointer stays at index zero.
                val slotIndex by animateFloatAsState(
                    targetValue = (selectedIndex + slot.position).toFloat(),
                    animationSpec = spring(stiffness = 500f),
                    label = "Card order",
                )
                val position = { slotIndex - (motion?.position ?: selectedIndex.toFloat()) }
                WheelChip(
                    slot = slot,
                    width = chipWidth.dp,
                    height = spacing - 6.dp,
                    isCompact = spacing < TWO_LINE_SPACING,
                    isLarge = spacing >= LARGE_SPACING,
                    onClick = onSelectSlot?.let { { it(slot) } },
                    modifier = Modifier
                        .centeredAt { centerY -> slotCenter(position(), spacing.toPx(), centerY) }
                        .graphicsLayer { alpha = slotAlpha(position()) }
                        .drawWithContent {
                            drawContent()
                            // The edge brightens as the card settles alongside the pointer.
                            val focus = (1f - abs(position())).coerceIn(0f, 1f)
                            val x = size.width - 3.dp.toPx()
                            drawLine(
                                pointer.copy(alpha = focus),
                                Offset(x, 4.dp.toPx()),
                                Offset(x, size.height - 4.dp.toPx()),
                                strokeWidth = 3.dp.toPx(),
                            )
                        },
                )
            }
        }
    }
}

@Composable
private fun WheelChip(
    slot: WheelSlot,
    width: Dp,
    height: Dp,
    isCompact: Boolean,
    isLarge: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    // The selected card is solid, due cards are amber, and the rest of the collection stays quiet.
    val (container, content) = when (slot.kind) {
        SlotKind.CURRENT -> colors.primary to colors.onPrimary
        SlotKind.DUE -> colors.tertiaryContainer to colors.onTertiaryContainer
        SlotKind.SAVED -> colors.surfaceContainerHighest to colors.onSurfaceVariant
    }
    Surface(
        modifier = modifier
            .width(width)
            .height(height)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .testTag("slot-${slot.position}"),
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content,
        shadowElevation = if (slot.kind == SlotKind.CURRENT) 3.dp else 0.dp,
    ) {
        Box(contentAlignment = Alignment.CenterStart) {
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
                val typography = MaterialTheme.typography
                Column(modifier = Modifier.padding(horizontal = if (isLarge) 16.dp else 12.dp, vertical = 3.dp)) {
                    Text(
                        text = slot.topic,
                        style = if (isLarge) typography.titleMedium else typography.labelLarge,
                        fontWeight = weight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = slot.label,
                        style = if (isLarge) typography.bodySmall else typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer { alpha = 0.8f },
                    )
                }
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

// Up to 50 dp the chips keep their base size; beyond it, on large windows, the wheel and its chips grow (D-075).
private val BASE_SPACING = 50.dp
private val MAX_SPACING = 80.dp
private val MIN_SPACING = 28.dp
private val POINTER_ROOM = 40.dp

// Below this spacing, two lines of text no longer fit between two slots.
private val TWO_LINE_SPACING = 44.dp

// From this spacing, the chips have room for larger text.
private val LARGE_SPACING = 64.dp
