package dev.sabti.againandagain.core.storage

import app.cash.sqldelight.db.SqlDriver
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class SettingRepositoryTest {
    private val driver: SqlDriver = createTestSqlDriver()

    @AfterTest
    fun closeDriver() {
        driver.close()
    }

    @Test
    fun joinDelayIsOneDayWhenNothingIsStored() = runSettingTest { settings ->
        assertEquals(1.days, settings.joinDelay())
    }

    @Test
    fun savedJoinDelayIsReadBack() = runSettingTest { settings ->
        settings.saveJoinDelay(6.hours)

        assertEquals(6.hours, settings.joinDelay())
    }

    @Test
    fun noDelayCanBeStored() = runSettingTest { settings ->
        settings.saveJoinDelay(Duration.ZERO)

        assertEquals(Duration.ZERO, settings.joinDelay())
    }

    @Test
    fun unreadableValueFallsBackToTheDefault() = runSettingTest { settings ->
        WheelDatabase(driver).settingQueries.saveSetting(key = "join_delay_millis", value_ = "soon")

        assertEquals(1.days, settings.joinDelay())
    }

    @Test
    fun reminderIsOffAtNineWhenNothingIsStored() = runSettingTest { settings ->
        assertEquals(ReminderSettings(), settings.reminderSettings())
    }

    @Test
    fun savedReminderIsReadBack() = runSettingTest { settings ->
        settings.saveReminderSettings(ReminderSettings(isEnabled = true, minuteOfDay = 20 * 60))

        assertEquals(ReminderSettings(isEnabled = true, minuteOfDay = 1200), settings.reminderSettings())
    }

    @Test
    fun unreadableReminderFallsBackToTheDefault() = runSettingTest { settings ->
        val queries = WheelDatabase(driver).settingQueries
        queries.saveSetting(key = "reminder_enabled", value_ = "maybe")
        queries.saveSetting(key = "reminder_minute_of_day", value_ = "5000")

        assertEquals(ReminderSettings(), settings.reminderSettings())
    }

    @Test
    fun appearanceIsLightUntilAnotherIsSaved() = runSettingTest { settings ->
        assertEquals(Appearance.LIGHT, settings.appearance())

        settings.saveAppearance(Appearance.SYSTEM)

        assertEquals(Appearance.SYSTEM, settings.appearance())
    }

    @Test
    fun unreadableAppearanceFallsBackToLight() = runSettingTest { settings ->
        WheelDatabase(driver).settingQueries.saveSetting(key = "appearance", value_ = "sepia")

        assertEquals(Appearance.LIGHT, settings.appearance())
    }

    private fun runSettingTest(block: suspend TestScope.(SettingRepository) -> Unit) = runTest {
        block(SettingRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler)))
    }
}
