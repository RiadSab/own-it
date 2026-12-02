package dev.sabti.againandagain.ui

import androidx.compose.ui.window.ComposeUIViewController
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.UIKit.UIViewController

/** The Swift entry point into the shared wheel. */
object IosWheel {
    private val dependencies by lazy {
        phoneAppDependencies(
            database = WheelDatabase(createSqlDriver()),
            databaseDispatcher = Dispatchers.IO,
            utcOffset = ::systemUtcOffset,
        )
    }

    /** Hosts the shared screens on iOS. Each window uses the same local wheel. */
    fun makeViewController(): UIViewController = ComposeUIViewController {
        App(dependencies)
    }
}
