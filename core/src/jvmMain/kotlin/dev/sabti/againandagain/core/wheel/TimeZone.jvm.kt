package dev.sabti.againandagain.core.wheel

import java.util.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Returns the current offset of this computer's time zone from UTC, summer time included. */
fun systemUtcOffset(): Duration = TimeZone.getDefault().getOffset(System.currentTimeMillis()).milliseconds
