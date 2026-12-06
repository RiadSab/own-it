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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Opens an ephemeral, loopback-only TCP adapter to the existing pinned HTTPS client. */
internal class RelayPhoneTransport(private val origin: String) {
    suspend fun <T> request(
        route: RelayRoute,
        exchange: suspend (String) -> SyncNetworkResult<T>,
    ): SyncNetworkResult<T> {
        var result = connect(route, exchange)
        // The desktop re-registers its slot after each stream. Give it time to become available.
        for (pause in listOf(400L, 700L)) {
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
        } catch (cancelled: CancellationException) {
            throw cancelled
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
