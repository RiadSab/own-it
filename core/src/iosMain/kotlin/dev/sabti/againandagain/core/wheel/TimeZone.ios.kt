package dev.sabti.againandagain.core.wheel

import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.localTimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Returns the current offset of the system time zone from UTC, including daylight saving time. */
fun systemUtcOffset(): Duration = NSTimeZone.localTimeZone.secondsFromGMTForDate(NSDate()).seconds
