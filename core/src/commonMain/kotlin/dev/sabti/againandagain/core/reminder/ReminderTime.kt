package dev.sabti.againandagain.core.reminder

import dev.sabti.againandagain.core.wheel.endOfLocalDay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Returns the next moment after [now] when the clock in the user's time zone, [utcOffset] away from UTC,
 * shows [minuteOfDay]: later today, or tomorrow when that time has passed.
 */
fun nextReminderAt(now: Instant, minuteOfDay: Int, utcOffset: Duration): Instant {
    val startOfToday = endOfLocalDay(now, utcOffset) - 1.days
    val today = startOfToday + minuteOfDay.minutes
    return if (today > now) today else today + 1.days
}
