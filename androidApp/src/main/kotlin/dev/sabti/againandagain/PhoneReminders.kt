package dev.sabti.againandagain

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.ui.Reminders
import kotlinx.coroutines.CompletableDeferred

/**
 * The phone's daily reminder for the shared settings screen (D-047). It must be created in the activity's
 * `onCreate`, because that is where Android lets an activity register for the permission dialog's result.
 */
class PhoneReminders(private val activity: ComponentActivity) : Reminders {
    private var pendingRequest: CompletableDeferred<Boolean>? = null
    private val permissionLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        pendingRequest?.complete(isGranted)
        pendingRequest = null
    }

    override suspend fun requestPermission(): Boolean {
        // Before Android 13, apps may show notifications without asking.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return true
        val request = CompletableDeferred<Boolean>().also { pendingRequest = it }
        permissionLauncher.launch(permission)
        return request.await()
    }

    override fun schedule(settings: ReminderSettings) {
        ReminderScheduler.schedule(activity.applicationContext, settings)
    }
}
