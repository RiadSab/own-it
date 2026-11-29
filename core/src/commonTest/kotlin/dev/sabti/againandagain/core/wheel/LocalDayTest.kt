package dev.sabti.againandagain.core.wheel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class LocalDayTest {
    private val paris = 1.hours
    private val newYork = -5.hours

    @Test
    fun endOfDayInUtc() {
        assertEquals(
            Instant.parse("2026-12-02T00:00:00Z"),
            endOfLocalDay(Instant.parse("2026-12-01T09:00:00Z"), Duration.ZERO),
        )
    }

    @Test
    fun endOfDayAheadOfUtc() {
        // 09:00 in Paris; the local day ends at midnight Paris time, 23:00 UTC.
        assertEquals(
            Instant.parse("2026-12-01T23:00:00Z"),
            endOfLocalDay(Instant.parse("2026-12-01T08:00:00Z"), paris),
        )
    }

    @Test
    fun endOfDayBehindUtcWhenUtcIsAlreadyTheNextDay() {
        // 02:00 UTC on 2 December is still 21:00 on 1 December in New York.
        assertEquals(
            Instant.parse("2026-12-02T05:00:00Z"),
            endOfLocalDay(Instant.parse("2026-12-02T02:00:00Z"), newYork),
        )
    }

    @Test
    fun localDateFollowsTheOffset() {
        val lateEvening = Instant.parse("2026-12-01T23:30:00Z")

        assertEquals("2026-12-01", localDate(lateEvening, Duration.ZERO))
        assertEquals("2026-12-02", localDate(lateEvening, paris))
        assertEquals("2026-12-01", localDate(lateEvening, newYork))
        assertEquals("2026-12-02", localDate(Instant.parse("2026-12-01T18:30:00Z"), 5.hours + 30.minutes))
    }

    @Test
    fun daysBetweenCountsCalendarDaysNotHours() {
        val evening = Instant.parse("2026-12-01T22:00:00Z")

        assertEquals(
            0,
            localDaysBetween(from = evening, to = Instant.parse("2026-12-01T23:59:00Z"), utcOffset = Duration.ZERO),
        )
        assertEquals(
            1,
            localDaysBetween(from = evening, to = Instant.parse("2026-12-02T00:01:00Z"), utcOffset = Duration.ZERO),
        )
        assertEquals(
            3,
            localDaysBetween(from = evening, to = Instant.parse("2026-12-04T08:00:00Z"), utcOffset = Duration.ZERO),
        )
    }

    @Test
    fun datesBefore1970AreStillCorrect() {
        assertEquals("1969-12-31", localDate(Instant.parse("1969-12-31T12:00:00Z"), Duration.ZERO))
    }
}
