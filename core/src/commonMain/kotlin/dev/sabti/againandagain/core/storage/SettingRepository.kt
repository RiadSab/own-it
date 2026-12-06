package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.Scheduler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Stores the settings that every process shares: the join delay (D-038), the daily reminder (D-047) and the
 * appearance (D-089).
 *
 * @param dispatcher where the blocking database calls run, usually `Dispatchers.IO`.
 */
class SettingRepository(database: WheelDatabase, private val dispatcher: CoroutineDispatcher) {
    private val queries = database.settingQueries

    /** Reads device-local configuration, such as sync credentials. These values never enter card sync. */
    suspend fun localValue(key: String): String? = withContext(dispatcher) {
        queries.selectSetting(key).executeAsOneOrNull()
    }

    /** Stores device-local configuration, such as a pairing or a sync checkpoint. */
    suspend fun saveLocalValue(key: String, value: String) {
        withContext(dispatcher) { queries.saveSetting(key, value) }
    }

    /** Returns the stored join delay, or [Scheduler.DEFAULT_JOIN_DELAY] when none is stored or it cannot be read. */
    suspend fun joinDelay(): Duration = withContext(dispatcher) {
        queries.selectSetting(JOIN_DELAY_KEY).executeAsOneOrNull()
            ?.toLongOrNull()
            ?.milliseconds
            ?: Scheduler.DEFAULT_JOIN_DELAY
    }

    /** Stores the join delay, in milliseconds. */
    suspend fun saveJoinDelay(delay: Duration) {
        withContext(dispatcher) {
            queries.saveSetting(key = JOIN_DELAY_KEY, value_ = delay.inWholeMilliseconds.toString())
        }
    }

    /** Returns the stored daily reminder, or the default (off, at 09:00) for anything not stored or unreadable. */
    suspend fun reminderSettings(): ReminderSettings = withContext(dispatcher) {
        val defaults = ReminderSettings()
        ReminderSettings(
            isEnabled = queries.selectSetting(REMINDER_ENABLED_KEY).executeAsOneOrNull()?.toBooleanStrictOrNull()
                ?: defaults.isEnabled,
            minuteOfDay = queries.selectSetting(REMINDER_MINUTE_KEY).executeAsOneOrNull()?.toIntOrNull()
                ?: defaults.minuteOfDay,
        ).takeIf { it.isValid() } ?: defaults
    }

    /** Stores the daily reminder. */
    suspend fun saveReminderSettings(settings: ReminderSettings) {
        withContext(dispatcher) {
            queries.transaction {
                queries.saveSetting(key = REMINDER_ENABLED_KEY, value_ = settings.isEnabled.toString())
                queries.saveSetting(key = REMINDER_MINUTE_KEY, value_ = settings.minuteOfDay.toString())
            }
        }
    }

    /** Returns the stored appearance, or [Appearance.DEFAULT] when none is stored or it cannot be read. */
    suspend fun appearance(): Appearance = withContext(dispatcher) {
        Appearance.fromStored(queries.selectSetting(APPEARANCE_KEY).executeAsOneOrNull())
    }

    /** Stores the appearance of this device. */
    suspend fun saveAppearance(appearance: Appearance) {
        withContext(dispatcher) { queries.saveSetting(key = APPEARANCE_KEY, value_ = appearance.name) }
    }

    private companion object {
        const val APPEARANCE_KEY = "appearance"
        const val JOIN_DELAY_KEY = "join_delay_millis"
        const val REMINDER_ENABLED_KEY = "reminder_enabled"
        const val REMINDER_MINUTE_KEY = "reminder_minute_of_day"
    }
}
