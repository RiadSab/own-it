package dev.sabti.againandagain

import android.content.Context
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import dev.sabti.againandagain.ui.AppDependencies
import dev.sabti.againandagain.ui.everyInterval
import kotlinx.coroutines.Dispatchers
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
        return AppDependencies(
            wheel = RevisionWheel(
                CardRepository(database, Dispatchers.IO),
                SettingRepository(database, Dispatchers.IO),
                Clock.System,
            ),
            // No other process writes to the phone's database, so a periodic reload is enough for cards to become due.
            refreshSignals = everyInterval(1.minutes),
            utcOffset = ::systemUtcOffset,
        )
    }
}
