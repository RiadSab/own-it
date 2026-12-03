package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.webHost

@Composable
internal fun ReadingLink(reading: CardSource.Link, onOpened: () -> Unit, modifier: Modifier = Modifier) {
    val host = remember(reading) { reading.webHost() }
    val handler = LocalUriHandler.current
    var openFailed by remember(reading) { mutableStateOf(false) }
    Column(modifier) {
        if (host == null) {
            Text("Edit this card to add a valid web link.", style = MaterialTheme.typography.bodySmall)
        } else {
            Text(host, style = MaterialTheme.typography.labelMedium)
            OutlinedButton(onClick = {
                try {
                    handler.openUri(reading.url)
                } catch (_: Exception) {
                    openFailed = true
                    return@OutlinedButton
                }
                openFailed = false
                onOpened()
            }) { Text("Open reading") }
            if (openFailed) {
                Text("Couldn’t open a browser. You can copy this address.", style = MaterialTheme.typography.bodySmall)
                SelectionContainer { Text(reading.url, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
