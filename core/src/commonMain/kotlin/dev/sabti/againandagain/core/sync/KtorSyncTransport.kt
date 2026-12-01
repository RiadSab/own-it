package dev.sabti.againandagain.core.sync

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.io.readString
import kotlinx.serialization.json.Json

/** Shared HTTP client for Android and JVM, with bounded messages, timeouts and no credential-bearing redirects. */
class KtorSyncTransport(
    private val client: HttpClient = HttpClient(CIO) {
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = 3000
            requestTimeoutMillis = 15000
            socketTimeoutMillis = 10000
        }
    },
) : SyncTransport,
    AutoCloseable {
    /** Exchanges a typed code or QR secret without sending any cards before authentication succeeds. */
    override suspend fun pair(address: String, credential: String): SyncNetworkResult<SyncIdentity> =
        performRequest(address = address, path = "/pair", credential = credential, body = "") { body ->
            try {
                val identity = Json.decodeFromString<SyncIdentity>(body)
                if (identity.databaseId.isBlank() || identity.secret.length < 32) {
                    SyncNetworkResult.Invalid
                } else {
                    SyncNetworkResult.Success(identity)
                }
            } catch (_: IllegalArgumentException) {
                SyncNetworkResult.Invalid
            }
        }

    /** Exchanges versioned JSON and validates every received card before returning success. */
    override suspend fun exchange(address: String, secret: String, request: SyncRequest): SyncNetworkResult<SyncReply> =
        performRequest(
            address = address,
            path = "/sync",
            credential = secret,
            body = SyncJson.encodeRequest(request),
        ) { body ->
            when (val decoded = SyncJson.decodeReply(body)) {
                is SyncDecode.Valid -> SyncNetworkResult.Success(decoded.value)
                SyncDecode.Invalid, SyncDecode.UnsupportedVersion -> SyncNetworkResult.Invalid
            }
        }

    /** Releases the client's connections when its owner is disposed. */
    override fun close() = client.close()

    private suspend fun <T> performRequest(
        address: String,
        path: String,
        credential: String,
        body: String,
        decode: (String) -> SyncNetworkResult<T>,
    ): SyncNetworkResult<T> {
        val normalized = normalizeSyncAddress(address) ?: return SyncNetworkResult.Invalid
        if (body.encodeToByteArray().size > SyncJson.MAX_MESSAGE_BYTES) return SyncNetworkResult.TooLarge
        return try {
            val response = client.post(normalized + path) {
                header("Authorization", "Bearer $credential")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            when (response.status.value) {
                200 -> {
                    val buffer = response.bodyAsChannel().readBuffer(SyncJson.MAX_MESSAGE_BYTES.toLong() + 1)
                    if (buffer.size >
                        SyncJson.MAX_MESSAGE_BYTES
                    ) {
                        SyncNetworkResult.TooLarge
                    } else {
                        decode(buffer.readString())
                    }
                }

                401, 409 -> SyncNetworkResult.Unauthorized

                413 -> SyncNetworkResult.TooLarge

                in 500..599 -> SyncNetworkResult.Unreachable

                else -> SyncNetworkResult.Invalid
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SyncNetworkResult.Unreachable
        }
    }
}
