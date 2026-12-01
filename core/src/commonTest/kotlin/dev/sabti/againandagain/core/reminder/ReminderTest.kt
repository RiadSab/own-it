package dev.sabti.againandagain.core.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class ReminderTest {
    @Test
    fun reminderIsOffAtNineByDefault() {
        assertEquals(ReminderSettings(isEnabled = false, minuteOfDay = 540), ReminderSettings())
    }

    @Test
    fun timeMustBeATimeOfDay() {
        assertTrue(ReminderSettings(minuteOfDay = 0).isValid())
        assertTrue(ReminderSettings(minuteOfDay = 23 * 60 + 59).isValid())
        assertFalse(ReminderSettings(minuteOfDay = 24 * 60).isValid())
        assertFalse(ReminderSettings(minuteOfDay = -1).isValid())
    }

    @Test
    fun nextReminderIsLaterTodayWhenItsTimeHasNotCome() {
        assertEquals(
            Instant.parse("2026-12-01T09:00:00Z"),
            nextReminderAt(Instant.parse("2026-12-01T07:30:00Z"), minuteOfDay = 540, utcOffset = Duration.ZERO),
        )
    }

    @Test
    fun nextReminderIsTomorrowWhenItsTimeHasPassed() {
        assertEquals(
            Instant.parse("2026-12-02T09:00:00Z"),
            nextReminderAt(Instant.parse("2026-12-01T09:00:00Z"), minuteOfDay = 540, utcOffset = Duration.ZERO),
        )
    }

    @Test
    fun nextReminderFollowsTheTimeZone() {
        // 09:00 in Paris (UTC+1) is 08:00 UTC; at 07:30 UTC it is still to come today.
        assertEquals(
            Instant.parse("2026-12-01T08:00:00Z"),
            nextReminderAt(Instant.parse("2026-12-01T07:30:00Z"), minuteOfDay = 540, utcOffset = 1.hours),
        )
        // 23:30 UTC on 1 December is already 2 December in Paris, so 09:00 Paris that day.
        assertEquals(
            Instant.parse("2026-12-02T08:00:00Z"),
            nextReminderAt(Instant.parse("2026-12-01T23:30:00Z"), minuteOfDay = 540, utcOffset = 1.hours),
        )
    }
}
