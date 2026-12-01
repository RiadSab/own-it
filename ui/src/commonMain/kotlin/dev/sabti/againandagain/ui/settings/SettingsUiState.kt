package dev.sabti.againandagain.ui.settings

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * What the settings screen shows.
 *
 * @property joinDelay the stored delay before a new card joins the wheel, or `null` while loading.
 * @property options the delays the user can pick from.
 */
data class SettingsUiState(val joinDelay: Duration? = null, val options: List<Duration> = JOIN_DELAY_OPTIONS)

/** The join delays the settings offer, from right away to a week. */
val JOIN_DELAY_OPTIONS: List<Duration> = listOf(Duration.ZERO, 1.hours, 6.hours, 1.days, 2.days, 3.days, 7.days)
