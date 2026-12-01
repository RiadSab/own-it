package dev.sabti.againandagain.ui.wheel

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WheelGeometryTest {
    private val spacing = 40f
    private val centerY = 300f

    @Test
    fun slotUnderThePointerIsTheRightmostPointOfTheWheel() {
        val center = slotCenter(position = 0f, spacing = spacing, centerY = centerY)

        assertEquals(wheelRadius(spacing), center.x)
        assertEquals(centerY, center.y)
        assertEquals(260f, wheelRadius(spacing))
    }

    @Test
    fun slotsAreEvenlySpacedInHeightAndSitOnTheCircle() {
        val radius = wheelRadius(spacing)
        (-6..6).forEach { position ->
            val center = slotCenter(position.toFloat(), spacing, centerY)
            assertEquals(centerY + position * spacing, center.y)
            val distance = sqrt(center.x * center.x + (center.y - centerY) * (center.y - centerY))
            assertTrue(abs(distance - radius) < 0.01f, "slot $position is off the circle")
        }
    }

    @Test
    fun slotsAboveAndBelowThePointerMirrorEachOther() {
        assertEquals(slotCenter(3f, spacing, centerY).x, slotCenter(-3f, spacing, centerY).x)
    }

    @Test
    fun slotsMoveTowardsTheLeftEdgeAwayFromThePointer() {
        val xs = (0..6).map { slotCenter(it.toFloat(), spacing, centerY).x }

        assertEquals(xs.sortedDescending(), xs)
        assertTrue(xs.last() > 0f, "the last slot is still on screen")
    }

    @Test
    fun slotsPastTheEdgeSitOnTheLeftEdge() {
        assertEquals(0f, slotCenter(8f, spacing, centerY).x)
    }

    @Test
    fun slotsFadeOutPastTheLastVisibleOne() {
        assertEquals(1f, slotAlpha(0f))
        assertEquals(1f, slotAlpha(6f))
        assertEquals(1f, slotAlpha(-6f))
        assertEquals(0.5f, slotAlpha(6.5f))
        assertEquals(0f, slotAlpha(7f))
        assertEquals(0f, slotAlpha(-9f))
    }
}
