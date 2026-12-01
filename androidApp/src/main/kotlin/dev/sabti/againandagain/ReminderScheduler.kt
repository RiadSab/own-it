package dev.sabti.againandagain

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.core.reminder.nextReminderAt
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

/** Schedules the daily reminder with WorkManager, which keeps it across app restarts and reboots (D-047). */
object ReminderScheduler {
    private const val WORK_NAME = "daily-reminder"

    /** Runs the reminder every day from the next time [settings] give, or cancels it when they are off. */
    fun schedule(context: Context, settings: ReminderSettings) {
        val workManager = WorkManager.getInstance(context)
        if (!settings.isEnabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val now = Clock.System.now()
        val firstRun = nextReminderAt(now, settings.minuteOfDay, systemUtcOffset())
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay((firstRun - now).inWholeMilliseconds, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }
}
