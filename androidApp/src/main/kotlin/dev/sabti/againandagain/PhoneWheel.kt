package dev.sabti.againandagain

import android.content.Context
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.sync.KtorSyncTransport
import dev.sabti.againandagain.core.sync.PhoneSync
import dev.sabti.againandagain.core.sync.SyncSettings
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import dev.sabti.againandagain.ui.AppDependencies
import dev.sabti.againandagain.ui.everyInterval
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Opens the phone's wheel once per process, so that recreated activities share one database connection. */
object PhoneWheel {
    @Volatile
    private var instance: AppDependencies? = null

    /** Returns the dependencies of the shared screens, opening the database on first use. */
    fun dependencies(context: Context): AppDependencies = instance ?: synchronized(this) {
        instance ?: create(context.applicationContext).also { instance = it }
    }

    private fun create(context: Context): AppDependencies {
        val database = WheelDatabase(createSqlDriver(context))
        val repository = CardRepository(database, Dispatchers.IO)
        val settings = SettingRepository(database, Dispatchers.IO)
        return AppDependencies(
            wheel = RevisionWheel(
                repository,
                settings,
                Clock.System,
            ),
            refreshSignals = merge(everyInterval(1.minutes), repository.changes.drop(1).map { Unit }),
            utcOffset = ::systemUtcOffset,
            phoneSync = PhoneSync(repository, SyncSettings(settings), KtorSyncTransport(), Clock.System),
        )
    }
}
