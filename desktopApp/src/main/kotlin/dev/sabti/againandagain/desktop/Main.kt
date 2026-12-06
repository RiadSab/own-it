package dev.sabti.againandagain.desktop

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.sabti.againandagain.core.AppInfo
import dev.sabti.againandagain.core.assistant.connect.DesktopAssistantConnections
import dev.sabti.againandagain.core.assistant.connect.MCP_SERVER_FLAG
import dev.sabti.againandagain.core.assistant.connect.currentDesktopLaunch
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.DataVersionWatcher
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.storage.defaultDatabaseFile
import dev.sabti.againandagain.core.sync.DesktopCertificate
import dev.sabti.againandagain.core.sync.LocalSyncServer
import dev.sabti.againandagain.core.sync.SyncSettings
import dev.sabti.againandagain.core.sync.configuredRelayOrigin
import dev.sabti.againandagain.core.sync.newPairingCode
import dev.sabti.againandagain.core.sync.newSyncSecret
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.systemUtcOffset
import dev.sabti.againandagain.mcp.runStdioServer
import dev.sabti.againandagain.ui.App
import dev.sabti.againandagain.ui.AppDependencies
import dev.sabti.againandagain.ui.everyInterval
import dev.sabti.againandagain.ui.pairing.DesktopPairing
import dev.sabti.againandagain.ui.pairing.encodePairingQr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import kotlin.io.path.Path
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

// The class that holds main(), which assistant apps start with --mcp.
private const val MAIN_CLASS = "dev.sabti.againandagain.desktop.MainKt"

/**
 * Entry point of the desktop app: opens the wheel shared with the MCP server and shows it in a window. Started with
 * [MCP_SERVER_FLAG], it serves the wheel to an assistant app over stdio instead, without a window (D-084).
 */
fun main(args: Array<String>) {
    if (MCP_SERVER_FLAG in args) return runStdioServer()
    val databaseFile = defaultDatabaseFile()
    val driver = createSqlDriver(databaseFile)
    val database = WheelDatabase(driver)
    val repository = CardRepository(database, Dispatchers.IO)
    val settings = SettingRepository(database, Dispatchers.IO)
    val syncSettings = SyncSettings(settings)
    val identity = runBlocking { syncSettings.desktopIdentity(::newSyncSecret) }
    val certificate = runBlocking { DesktopCertificate.load(syncSettings, Clock.System) }
    val syncServer = LocalSyncServer(repository, identity, certificate, Clock.System)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    scope.launch { syncServer.start() }
    val relay = configuredRelayOrigin?.let { origin ->
        runBlocking { relayPairing(origin, settings, syncSettings, syncServer, scope) }
    }
    val dependencies = AppDependencies(
        wheel = RevisionWheel(
            repository,
            settings,
            Clock.System,
        ),
        // Cards saved by an assistant through the MCP server show up within 2 seconds (D-039).
        refreshSignals = merge(DataVersionWatcher(databaseFile, Dispatchers.IO).changes, everyInterval(1.minutes)),
        utcOffset = ::systemUtcOffset,
    )
    val assistantApps = DesktopAssistantConnections(
        launch = currentDesktopLaunch(mainClass = MAIN_CLASS),
        home = Path(System.getProperty("user.home")),
        osName = System.getProperty("os.name").orEmpty(),
        environment = System::getenv,
        dispatcher = Dispatchers.IO,
    )
    val icon = windowIcon()
    application {
        Window(
            onCloseRequest = {
                scope.cancel()
                syncServer.close()
                driver.close()
                exitApplication()
            },
            title = AppInfo.NAME,
            icon = icon,
            state = rememberWindowState(width = 1000.dp, height = 680.dp),
        ) {
            App(
                dependencies,
                desktopPairing = DesktopPairing(
                    syncServer.state,
                    syncServer.pairing,
                    certificate.sha256,
                    ::newPairingCode,
                    ::encodePairingQr,
                    relay,
                ),
                assistantApps = assistantApps,
            )
        }
    }
}

// The wheel icon for the title bar and the task bar (D-096). An installed app also has it in its package.
private fun windowIcon(): Painter? = Thread.currentThread().contextClassLoader
    .getResourceAsStream("own-it-window.png")
    ?.use { BitmapPainter(Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }
