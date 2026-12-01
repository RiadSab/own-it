package dev.sabti.againandagain.core.reminder

/**
 * The daily reminder (D-047).
 *
 * @property isEnabled whether the reminder is on; it is off until the user turns it on.
 * @property minuteOfDay the time of the reminder in the user's time zone, in minutes after midnight.
 */
data class ReminderSettings(val isEnabled: Boolean = false, val minuteOfDay: Int = DEFAULT_MINUTE_OF_DAY) {
    /** Returns whether [minuteOfDay] is a time of day, from 00:00 to 23:59. */
    fun isValid(): Boolean = minuteOfDay in 0 until MINUTES_PER_DAY

    companion object {
        /** 09:00. */
        const val DEFAULT_MINUTE_OF_DAY = 9 * 60

        /** The number of minutes in a day. */
        const val MINUTES_PER_DAY = 24 * 60
    }
}
