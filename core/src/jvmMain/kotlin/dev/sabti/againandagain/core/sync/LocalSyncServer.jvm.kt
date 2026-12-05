package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.CardRepository
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.engine.sslConnector
import io.ktor.server.netty.Netty
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.io.readString
import kotlin.time.Clock

/**
 * Platform adapter for the desktop's HTTPS listener, which presents [certificate] (D-085). All endpoint and merge
 * rules stay in common code.
 */
class LocalSyncServer(
    repository: CardRepository,
    identity: SyncIdentity,
    certificate: DesktopCertificate,
    clock: Clock,
    private val port: Int = DEFAULT_SYNC_PORT,
) {
    /** The pairing window, opened only by the desktop pairing screen. */
    val pairing = PairingSession(identity, clock)
    private val service = SyncService(repository, pairing)
    private val _state = MutableStateFlow(SyncServerState())
    private val server = embeddedServer(
        Netty,
        configure = {
            sslConnector(
                keyStore = certificate.keyStore,
                keyAlias = DesktopCertificate.ALIAS,
                keyStorePassword = certificate::password,
                privateKeyPassword = certificate::password,
            ) {
                host = "0.0.0.0"
                port = this@LocalSyncServer.port
            }
        },
    ) { syncRoutes(service) }

    /** Current listener addresses or a recoverable startup problem. */
    val state: StateFlow<SyncServerState> = _state.asStateFlow()

    /** Starts without blocking the desktop UI, returning a problem instead of closing the app if the port is busy. */
    suspend fun start() {
        try {
            server.start(wait = false)
            val actualPort = server.engine.resolvedConnectors().first().port
            _state.value = SyncServerState(isStarting = false, addresses = localSyncAddresses(actualPort))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.value =
                SyncServerState(
                    isStarting = false,
                    problem = "Sync could not start. Close the other copy of the app and reopen it.",
                )
        }
    }

    /** Stops accepting requests before the desktop database is closed. */
    fun close() {
        server.stop(gracePeriodMillis = 0, timeoutMillis = 1000)
    }

    companion object {
        /** Stable local-network port, so a paired phone can reconnect after the desktop app restarts. */
        const val DEFAULT_SYNC_PORT: Int = 53217
    }
}

internal fun Application.syncRoutes(service: SyncService) {
    routing {
        post("/pair") {
            val reply = service.pair(call.request.headers["Authorization"])
            call.respondText(
                reply.body,
                if (reply.status ==
                    200
                ) {
                    ContentType.Application.Json
                } else {
                    ContentType.Text.Plain
                },
                HttpStatusCode.fromValue(reply.status),
            )
        }
        post("/sync") {
            val authorization = call.request.headers["Authorization"]
            if (!service.pairing.acceptsSync(authorization)) {
                call.respondText("Pair again with the computer.", status = HttpStatusCode.Unauthorized)
                return@post
            }
            val buffer = call.receiveChannel().readBuffer(SyncJson.MAX_MESSAGE_BYTES.toLong() + 1)
            if (buffer.size > SyncJson.MAX_MESSAGE_BYTES) {
                call.respondText("Sync is too large.", status = HttpStatusCode.PayloadTooLarge)
                return@post
            }
            val reply = service.sync(authorization, buffer.readString())
            call.respondText(
                reply.body,
                if (reply.status ==
                    200
                ) {
                    ContentType.Application.Json
                } else {
                    ContentType.Text.Plain
                },
                HttpStatusCode.fromValue(reply.status),
            )
        }
    }
}
