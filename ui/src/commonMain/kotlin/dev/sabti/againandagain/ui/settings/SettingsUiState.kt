package dev.sabti.againandagain.ui.settings

import dev.sabti.againandagain.core.reminder.ReminderSettings
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * What the settings screen shows.
 *
 * @property joinDelay the stored delay before a new card joins the wheel, or `null` while loading.
 * @property options the delays the user can pick from.
 * @property reminder the daily reminder, or `null` while loading or where the platform has no reminders.
 * @property reminderTimes the times of day, in minutes after midnight, the user can pick for the reminder.
 * @property isNotificationPermissionDenied whether the user refused notifications, so reminders cannot be shown.
 */
data class SettingsUiState(
    val joinDelay: Duration? = null,
    val options: List<Duration> = JOIN_DELAY_OPTIONS,
    val reminder: ReminderSettings? = null,
    val reminderTimes: List<Int> = REMINDER_TIMES,
    val isNotificationPermissionDenied: Boolean = false,
)

/** The join delays the settings offer, from right away to a week. */
val JOIN_DELAY_OPTIONS: List<Duration> = listOf(Duration.ZERO, 1.hours, 6.hours, 1.days, 2.days, 3.days, 7.days)

/** The reminder times the settings offer: 07:00, 08:00, 09:00, 12:00, 18:00, 20:00 and 21:00. */
val REMINDER_TIMES: List<Int> = listOf(7, 8, 9, 12, 18, 20, 21).map { it * 60 }
