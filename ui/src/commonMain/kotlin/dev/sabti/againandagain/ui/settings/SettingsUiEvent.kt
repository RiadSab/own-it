package dev.sabti.againandagain.ui.settings

import kotlin.time.Duration

/** What the user does on the settings screen. */
sealed interface SettingsUiEvent {
    /** Picks the delay before a new card joins the wheel. */
    data class SelectJoinDelay(val delay: Duration) : SettingsUiEvent

    /** Turns the daily reminder on or off. */
    data class SetReminderEnabled(val isEnabled: Boolean) : SettingsUiEvent

    /** Picks the time of the daily reminder, in minutes after midnight. */
    data class SelectReminderTime(val minuteOfDay: Int) : SettingsUiEvent
}
