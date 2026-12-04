package dev.sabti.againandagain.ui.wheel

import androidx.compose.ui.input.key.Key

/**
 * Where a key turns the wheel (D-075): the arrows move one card, Page Up and Page Down a wheel's half, and Home and
 * End go to the first and the last position.
 *
 * @return the new position, or `null` when the key does not turn the wheel or the wheel cannot move.
 */
fun wheelIndexAfterKey(key: Key, index: Int, count: Int): Int? {
    if (count < 2) return null
    val target = when (key) {
        Key.DirectionDown, Key.DirectionRight -> index + 1
        Key.DirectionUp, Key.DirectionLeft -> index - 1
        Key.PageDown -> index + LAST_VISIBLE_POSITION
        Key.PageUp -> index - LAST_VISIBLE_POSITION
        Key.MoveHome -> 0
        Key.MoveEnd -> count - 1
        else -> return null
    }.coerceIn(0, count - 1)
    return target.takeIf { it != index }
}
