package dev.sabti.againandagain.core.sync

import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.aSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

/**
 * Maintains an outbound registration while the desktop GUI is open (D-099). Each phone stream it receives is joined
 * to the app's own local HTTPS sync listener on [port], and nowhere else.
 *
 * @param origin the relay's `wss://` origin, from the build configuration.
 * @param registration the desktop's secret registration credential.
 * @param phoneToken the attachment credential that phones receive in the QR code.
 */
class DesktopRelay(private val origin: String, private val port: Int, registration: String, phoneToken: String) {
    private val registrationToken = registration

    /** The room and phone credential that the relay-capable QR code carries. */
    val route = RelayRoute(relayDigest("room", registration), phoneToken)
    private val _connected = MutableStateFlow(false)

    /** Whether the desktop is registered with the relay right now. */
    val connected = _connected.asStateFlow()

    /** Registers, serves phone streams, and reconnects with backoff until it is cancelled. */
    suspend fun run(): Nothing {
        val client = relayHttpClient()
        val selector = SelectorManager(Dispatchers.Default)
        try {
            var backoff = 500L
            while (true) {
                try {
                    client.webSocket("$origin${RelayWire.PREFIX}/desktop/${route.room}", request = {
                        bearerAuth(registrationToken)
                        header("X-Own-It-Phone-Verifier", relayDigest("phone", route.token))
                    }) {
                        if (control() == RelayWire.HELLO) {
                            _connected.value = true
                            backoff = 500L
                            if (control() == RelayWire.GO) {
                                // Make a new slot available promptly once this exchange ends.
                                backoff = 100L
                                val socket = aSocket(selector).tcp().connect("127.0.0.1", port)
                                try {
                                    tunnel(socket)
                                } finally {
                                    socket.close()
                                }
                            }
                        }
                    }
                } catch (_: CancellationException) {
                    // A closing WebSocket can report its own end as a cancellation ("Channel was cancelled"). Only the
                    // cancellation of this loop stops the registration; any other means: register again (D-103).
                    currentCoroutineContext().ensureActive()
                } catch (_: Exception) {
                    // A sleeping machine, restarted relay or local listener can recover on the next attempt.
                } finally {
                    _connected.value = false
                }
                delay(backoff + Random.nextLong(backoff / 2))
                backoff = (backoff * 2).coerceAtMost(15_000L)
            }
        } finally {
            client.close()
            selector.close()
        }
    }
}

private suspend fun WebSocketSession.control(): String? =
    (incoming.receiveCatching().getOrNull() as? Frame.Text)?.readText()
