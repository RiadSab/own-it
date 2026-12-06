package dev.sabti.againandagain.core.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readBytes
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select

internal fun relayHttpClient() = platformRelayClient {
    followRedirects = false
    install(WebSockets) { maxFrameSize = RelayWire.FRAME_BYTES.toLong() }
}

internal expect fun platformRelayClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient

/** Moves only bytes of the inner TLS connection. A closed half ends the tunnel and frees the other half. */
internal suspend fun WebSocketSession.tunnel(socket: Socket) = coroutineScope {
    val upload = async {
        val input = socket.openReadChannel()
        val chunk = ByteArray(RelayWire.FRAME_BYTES)
        while (true) {
            val count = input.readAvailable(chunk)
            if (count == -1) break
            if (count > 0) send(Frame.Binary(true, chunk.copyOf(count)))
        }
    }
    val download = async {
        val output = socket.openWriteChannel(autoFlush = true)
        for (frame in incoming) {
            require(frame is Frame.Binary && frame.fin && frame.data.size <= RelayWire.FRAME_BYTES)
            output.writeFully(frame.readBytes())
        }
    }
    try {
        select {
            upload.onAwait { }
            download.onAwait { }
        }
    } finally {
        upload.cancel()
        download.cancel()
        socket.close()
    }
}
