package dev.sabti.againandagain.ui

import androidx.compose.ui.window.ComposeUIViewController
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import dev.sabti.againandagain.ui.pairing.IosQrScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.UIKit.UIUserInterfaceStyle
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
    fun makeViewController(): UIViewController {
        var host: UIViewController? = null
        val controller = ComposeUIViewController {
            App(
                dependencies,
                qrScanner = IosQrScanner { host },
                onThemeApplied = { appearance, _ ->
                    host?.overrideUserInterfaceStyle = appearance.userInterfaceStyle()
                },
            )
        }
        host = controller
        return controller
    }

    // A fixed style makes the status bar and keyboard match the app; the system's style stays readable for SYSTEM.
    private fun Appearance.userInterfaceStyle(): UIUserInterfaceStyle = when (this) {
        Appearance.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
        Appearance.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
        Appearance.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
    }
}
