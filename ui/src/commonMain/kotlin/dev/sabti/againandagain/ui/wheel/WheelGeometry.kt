package dev.sabti.againandagain.ui.wheel

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.sqrt

// Where the slots of the half-wheel sit (D-037). The wheel's center is on the left edge, halfway down, so the
// visible half runs from the top-left corner through the pointer on the right to the bottom-left corner.
// Slots are spaced evenly in height and sit where that height meets the circle, so that cards never overlap,
// even near the top and the bottom where the circle turns flat.

/** Slots 6 and -6 are the last ones on the wheel, at the bottom and at the top. */
const val LAST_VISIBLE_POSITION = 6

/** Returns the radius of a wheel whose slots are [spacing] apart in height: half a slot more than the last slot. */
fun wheelRadius(spacing: Float): Float = (LAST_VISIBLE_POSITION + 0.5f) * spacing

/**
 * Returns the center of the slot at [position] (0 under the pointer, positive below, negative above) on a wheel
 * whose center is at (0, [centerY]) and whose slots are [spacing] apart in height.
 */
fun slotCenter(position: Float, spacing: Float, centerY: Float): Offset {
    val radius = wheelRadius(spacing)
    val height = position * spacing
    val x = sqrt((radius * radius - height * height).coerceAtLeast(0f))
    return Offset(x = x, y = centerY + height)
}

/** Returns how visible the slot at [position] is: fully up to slot 6, fading out as it moves past the edge. */
fun slotAlpha(position: Float): Float = (LAST_VISIBLE_POSITION + 1 - abs(position)).coerceIn(0f, 1f)
