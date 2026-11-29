package dev.sabti.againandagain.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.sabti.againandagain.core.AppInfo
import dev.sabti.againandagain.ui.App

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = AppInfo.NAME,
        state = rememberWindowState(width = 480.dp, height = 640.dp),
    ) {
        App()
    }
}
