package dev.sabti.againandagain.ui.wheel

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WheelKeyboardTest {
    @Test
    fun arrowsMoveOneCardAndPagesHalfAWheel() {
        assertEquals(5, wheelIndexAfterKey(Key.DirectionDown, index = 4, count = 40))
        assertEquals(5, wheelIndexAfterKey(Key.DirectionRight, index = 4, count = 40))
        assertEquals(3, wheelIndexAfterKey(Key.DirectionUp, index = 4, count = 40))
        assertEquals(10, wheelIndexAfterKey(Key.PageDown, index = 4, count = 40))
        assertEquals(0, wheelIndexAfterKey(Key.PageUp, index = 4, count = 40))
    }

    @Test
    fun homeAndEndGoToTheEnds() {
        assertEquals(0, wheelIndexAfterKey(Key.MoveHome, index = 17, count = 40))
        assertEquals(39, wheelIndexAfterKey(Key.MoveEnd, index = 17, count = 40))
    }

    @Test
    fun keysThatCannotTurnTheWheelAreLeftToOthers() {
        assertNull(wheelIndexAfterKey(Key.DirectionUp, index = 0, count = 40))
        assertNull(wheelIndexAfterKey(Key.MoveEnd, index = 39, count = 40))
        assertNull(wheelIndexAfterKey(Key.DirectionDown, index = 0, count = 1))
        assertNull(wheelIndexAfterKey(Key.Enter, index = 3, count = 40))
    }
}
