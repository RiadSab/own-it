package dev.sabti.againandagain.core.wheel

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

// Days in the user's time zone, given as its offset from UTC, such as +1 hour for Paris in winter (D-031).

private val DAY_MILLIS = 1.days.inWholeMilliseconds

/** Returns the number of the local day that contains [instant], counted from 1970-01-01. */
fun localDayNumber(instant: Instant, utcOffset: Duration): Long =
    (instant + utcOffset).toEpochMilliseconds().floorDiv(DAY_MILLIS)

/** Returns the first moment of the local day after the one that contains [instant]. */
fun endOfLocalDay(instant: Instant, utcOffset: Duration): Instant =
    Instant.fromEpochMilliseconds((localDayNumber(instant, utcOffset) + 1) * DAY_MILLIS) - utcOffset

/** Returns the local date of [instant] as `YYYY-MM-DD`. */
fun localDate(instant: Instant, utcOffset: Duration): String =
    Instant.fromEpochMilliseconds(localDayNumber(instant, utcOffset) * DAY_MILLIS)
        .toString()
        .substringBefore('T')

/** Returns how many local days lie between the days of [from] and [to]: 0 for the same day, 1 for the next one. */
fun localDaysBetween(from: Instant, to: Instant, utcOffset: Duration): Long =
    localDayNumber(to, utcOffset) - localDayNumber(from, utcOffset)
