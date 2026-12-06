package dev.sabti.againandagain.relay

import dev.sabti.againandagain.core.sync.RelayWire
import dev.sabti.againandagain.core.sync.relayDigest
import io.ktor.http.HttpHeaders
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

fun main() {
    val port = System.getenv("PORT")?.toInt() ?: 8080
    embeddedServer(Netty, host = System.getenv("BIND_HOST") ?: "127.0.0.1", port = port) {
        relayModule(trustProxy = System.getenv("TRUST_RELAY_PROXY") == "true")
    }.start(wait = true)
}

internal fun Application.relayModule(trustProxy: Boolean = false) {
    install(WebSockets) {
        maxFrameSize = RelayWire.FRAME_BYTES.toLong()
        pingPeriodMillis = 20_000
        timeoutMillis = 10_000
        channels {
            incoming = bounded(4)
            outgoing = bounded(4)
        }
    }
    val relay = Rooms()
    routing {
        get("/healthz") { call.respondText("ok") }
        webSocket(RelayWire.PREFIX + "/desktop/{room}") {
            if (relay.allow(source(trustProxy))) relay.register(this)
        }
        webSocket(RelayWire.PREFIX + "/phone/{room}") {
            if (relay.allow(source(trustProxy))) relay.attach(this)
        }
    }
}

private fun DefaultWebSocketServerSession.source(trustProxy: Boolean): String =
    call.request.header("X-Real-IP")?.takeIf { trustProxy && it.matches(Regex("[0-9a-fA-F:.]{1,45}")) }
        ?: call.request.origin.remoteHost

private class Rooms {
    private val rooms = ConcurrentHashMap<String, Room>()
    private val desktops = Semaphore(96)
    private val phones = Semaphore(96)
    private val attempts = mutableMapOf<String, Int>()
    private var rateWindow = TimeSource.Monotonic.markNow()

    @Synchronized
    fun allow(source: String): Boolean {
        if (rateWindow.elapsedNow() >= 10.seconds) {
            attempts.clear()
            rateWindow = TimeSource.Monotonic.markNow()
        }
        val used = attempts[source] ?: if (attempts.size >= 4096) return false else 0
        if (used >= 120) return false
        attempts[source] = used + 1
        return true
    }

    suspend fun register(desktop: DefaultWebSocketServerSession) {
        val roomId = desktop.call.parameters["room"].orEmpty()
        val token = desktop.credential()
        val verifier = desktop.call.request.header("X-Own-It-Phone-Verifier").orEmpty()
        if (!RelayWire.credential.matches(token) || relayDigest("room", token) != roomId ||
            !RelayWire.digest.matches(verifier)
        ) {
            desktop.control(RelayWire.DENIED)
            return
        }
        if (!desktops.tryAcquire()) {
            desktop.control(RelayWire.BUSY)
            return
        }
        val room = Room(verifier)
        try {
            if (rooms.putIfAbsent(roomId, room) != null) {
                desktop.control(RelayWire.BUSY)
                return
            }
            desktop.control(RelayWire.HELLO)
            val phone = select<DefaultWebSocketServerSession?> {
                room.phone.onAwait { it }
                desktop.incoming.onReceiveCatching { null }
            } ?: return
            withTimeoutOrNull(45.seconds) {
                desktop.control(RelayWire.GO)
                phone.control(RelayWire.GO)
                forward(desktop, phone)
            }
        } finally {
            rooms.remove(roomId, room)
            room.finished.complete(Unit)
            desktops.release()
        }
    }

    suspend fun attach(phone: DefaultWebSocketServerSession) {
        val room = phone.call.parameters["room"]?.let(rooms::get)
        val token = phone.credential()
        when {
            room == null -> phone.control(RelayWire.OFFLINE)

            !RelayWire.credential.matches(token) ||
                !MessageDigest.isEqual(room.verifier.toByteArray(), relayDigest("phone", token).toByteArray()) ->
                phone.control(RelayWire.DENIED)

            !phones.tryAcquire() -> phone.control(RelayWire.BUSY)

            else -> try {
                if (room.phone.complete(phone)) room.finished.await() else phone.control(RelayWire.BUSY)
            } finally {
                phones.release()
            }
        }
    }

    private class Room(val verifier: String) {
        val phone = CompletableDeferred<DefaultWebSocketServerSession>()
        val finished = CompletableDeferred<Unit>()
    }
}

private fun DefaultWebSocketServerSession.credential(): String =
    call.request.header(HttpHeaders.Authorization)?.takeIf { it.startsWith("Bearer ") }
        ?.removePrefix("Bearer ").orEmpty()

private suspend fun DefaultWebSocketServerSession.control(value: String) = send(Frame.Text(value))

private suspend fun forward(left: DefaultWebSocketServerSession, right: DefaultWebSocketServerSession) =
    coroutineScope {
        suspend fun copy(from: DefaultWebSocketServerSession, to: DefaultWebSocketServerSession) {
            for (frame in from.incoming) {
                if (frame !is Frame.Binary || !frame.fin || frame.data.size > RelayWire.FRAME_BYTES) break
                to.send(frame)
            }
        }
        val outgoing = async { copy(left, right) }
        val incoming = async { copy(right, left) }
        try {
            select {
                outgoing.onAwait { }
                incoming.onAwait { }
            }
        } finally {
            outgoing.cancel()
            incoming.cancel()
        }
    }
