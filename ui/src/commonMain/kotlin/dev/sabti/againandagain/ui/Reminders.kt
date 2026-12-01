package dev.sabti.againandagain.ui

import dev.sabti.againandagain.core.reminder.ReminderSettings

/** The platform's daily reminder (D-047); only the Android app has one. */
interface Reminders {
    /** Asks the user to allow notifications when needed. Returns whether reminders can be shown. */
    suspend fun requestPermission(): Boolean

    /** Schedules the daily reminder to match [settings], or cancels it when they are off. */
    fun schedule(settings: ReminderSettings)
}
