package dev.sabti.againandagain

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import dev.sabti.againandagain.ui.text.reminderText

/** Shows the daily reminder when cards are due today, and nothing otherwise (D-047). */
class ReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val wheel = PhoneWheel.dependencies(applicationContext).wheel
        if (!wheel.reminderSettings().isEnabled) return Result.success()
        val text = reminderText(wheel.dueToday(systemUtcOffset()).size) ?: return Result.success()
        ReminderNotification.show(applicationContext, text)
        return Result.success()
    }
}
