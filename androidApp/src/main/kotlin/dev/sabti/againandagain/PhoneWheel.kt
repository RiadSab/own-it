package dev.sabti.againandagain

import android.content.Context
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import dev.sabti.againandagain.ui.AppDependencies
import dev.sabti.againandagain.ui.phoneAppDependencies
import kotlinx.coroutines.Dispatchers

/** Opens the phone's wheel once per process, so that recreated activities share one database connection. */
object PhoneWheel {
    @Volatile
    private var instance: AppDependencies? = null

    /** Returns the dependencies of the shared screens, opening the database on first use. */
    fun dependencies(context: Context): AppDependencies = instance ?: synchronized(this) {
        instance ?: create(context.applicationContext).also { instance = it }
    }

    private fun create(context: Context): AppDependencies = phoneAppDependencies(
        database = WheelDatabase(createSqlDriver(context)),
        databaseDispatcher = Dispatchers.IO,
        utcOffset = ::systemUtcOffset,
    )
}
