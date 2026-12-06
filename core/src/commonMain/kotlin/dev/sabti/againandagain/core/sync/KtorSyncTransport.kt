package dev.sabti.againandagain.core.sync

import io.ktor.client.HttpClient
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

/**
 * Shared HTTPS client side of sync, with bounded messages and a pinned certificate (D-085).
 *
 * @param clientFor creates a client that accepts only what its [CertificateTrust] accepts.
 */
class KtorSyncTransport(private val clientFor: (CertificateTrust) -> HttpClient = ::syncHttpClient) :
    SyncTransport,
    AutoCloseable {
    // The client for the pinned certificate, kept between syncs so that its connection can be reused.
    private var pinned: Pair<CertificateTrust, HttpClient>? = null

    /** Exchanges a typed code or QR secret without sending any cards before authentication succeeds. */
    override suspend fun pair(
        address: String,
        credential: String,
        certificateSha256: String?,
    ): SyncNetworkResult<PairedComputer> {
        val trust = CertificateTrust(certificateSha256)
        val client = clientFor(trust)
        return try {
            performRequest(
                client,
                trust,
                address = address,
                path = "/pair",
                credential = credential,
                body = "",
            ) { body ->
                val identity = try {
                    Json.decodeFromString<SyncIdentity>(body)
                } catch (_: IllegalArgumentException) {
                    return@performRequest SyncNetworkResult.Invalid
                }
                val certificate = trust.seenSha256
                if (identity.databaseId.isBlank() || identity.secret.length < 32 || certificate == null) {
                    SyncNetworkResult.Invalid
                } else {
                    SyncNetworkResult.Success(PairedComputer(identity, certificate))
                }
            }
        } finally {
            client.close()
        }
    }

    /** Exchanges versioned JSON and validates every received card before returning success. */
    override suspend fun exchange(
        address: String,
        secret: String,
        certificateSha256: String,
        request: SyncRequest,
    ): SyncNetworkResult<SyncReply> {
        val (trust, client) = pinnedClient(certificateSha256)
        return performRequest(
            client,
            trust,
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
    }

    /** Releases the client's connections when its owner is disposed. */
    override fun close() {
        pinned?.second?.close()
        pinned = null
    }

    private fun pinnedClient(certificateSha256: String): Pair<CertificateTrust, HttpClient> =
        pinned?.takeIf { it.first.pinnedSha256 == certificateSha256 } ?: run {
            close()
            val trust = CertificateTrust(certificateSha256)
            (trust to clientFor(trust)).also { pinned = it }
        }

    private suspend fun <T> performRequest(
        client: HttpClient,
        trust: CertificateTrust,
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
                    if (buffer.size > SyncJson.MAX_MESSAGE_BYTES) {
                        SyncNetworkResult.TooLarge
                    } else {
                        decode(buffer.readString())
                    }
                }

                401, 409 -> SyncNetworkResult.Unauthorized

                413 -> SyncNetworkResult.TooLarge

                in 500..599 -> SyncNetworkResult.DesktopUnavailable

                else -> SyncNetworkResult.Invalid
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Another certificate than the pinned one means another computer, or a new certificate: pair again.
            if (trust.isMismatch) SyncNetworkResult.Unauthorized else SyncNetworkResult.Unreachable
        }
    }
}
