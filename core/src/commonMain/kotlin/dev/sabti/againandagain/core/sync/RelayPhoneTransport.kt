package dev.sabti.againandagain.core.sync

import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.InetSocketAddress
import io.ktor.network.sockets.aSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Opens an ephemeral, loopback-only TCP adapter to the existing pinned HTTPS client. */
internal class RelayPhoneTransport(private val origin: String) {
    suspend fun <T> request(
        route: RelayRoute,
        exchange: suspend (String) -> SyncNetworkResult<T>,
    ): SyncNetworkResult<T> {
        var result = connect(route, exchange)
        // The desktop re-registers its slot after each stream, which can take seconds on a slow computer or network,
        // for example between pairing and the first sync. Wait up to about 5 seconds before reporting it offline.
        for (pause in DESKTOP_RETRY_PAUSES) {
            if (result != SyncNetworkResult.DesktopOffline) break
            delay(pause)
            result = connect(route, exchange)
        }
        return result
    }

    private suspend fun <T> connect(
        route: RelayRoute,
        exchange: suspend (String) -> SyncNetworkResult<T>,
    ): SyncNetworkResult<T> {
        val client = relayHttpClient()
        var result: SyncNetworkResult<T> = SyncNetworkResult.RelayUnavailable
        try {
            withTimeoutOrNull(20_000) {
                client.webSocket(urlString = "$origin${RelayWire.PREFIX}/phone/${route.room}", request = {
                    bearerAuth(route.token)
                }) {
                    result = when ((incoming.receiveCatching().getOrNull() as? Frame.Text)?.readText()) {
                        RelayWire.GO -> exchangeThroughLoopback(exchange)
                        RelayWire.OFFLINE, RelayWire.BUSY -> SyncNetworkResult.DesktopOffline
                        RelayWire.DENIED -> SyncNetworkResult.Unauthorized
                        else -> SyncNetworkResult.RelayUnavailable
                    }
                }
            }
        } catch (_: CancellationException) {
            // A closing WebSocket can report its own end as a cancellation; only a cancelled sync stops here (D-103).
            currentCoroutineContext().ensureActive()
        } catch (_: Exception) {
            // An exchange that already succeeded stays valid even if the WebSocket close failed.
        } finally {
            client.close()
        }
        return result
    }

    private suspend fun <T> WebSocketSession.exchangeThroughLoopback(
        exchange: suspend (String) -> SyncNetworkResult<T>,
    ): SyncNetworkResult<T> {
        val selector = SelectorManager(Dispatchers.Default)
        try {
            val listener = aSocket(selector).tcp().bind("127.0.0.1", 0)
            try {
                val port = (listener.localAddress as InetSocketAddress).port
                val bridge = launch {
                    val socket = listener.accept()
                    try {
                        tunnel(socket)
                    } finally {
                        socket.close()
                    }
                }
                return try {
                    exchange("https://127.0.0.1:$port")
                } finally {
                    bridge.cancelAndJoin()
                }
            } finally {
                listener.close()
            }
        } finally {
            selector.close()
        }
    }
}

// The pauses between attempts while the desktop's relay slot is not available, about 5.4 seconds in all.
private val DESKTOP_RETRY_PAUSES = listOf(300L, 600L, 1_000L, 1_500L, 2_000L)
