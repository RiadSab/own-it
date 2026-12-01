package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.CardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/** A protocol reply ready for an HTTP adapter. Expected failures contain no card data or credentials. */
data class SyncServiceReply(val status: Int, val body: String)

/** Shared endpoint rules; the desktop's Ktor adapter only reads and writes HTTP. */
class SyncService(private val repository: CardRepository, val pairing: PairingSession) {
    /** Exchanges a short-lived typed code or QR secret for the persistent database identity and bearer secret. */
    suspend fun pair(authorization: String?): SyncServiceReply = if (pairing.acceptsPairing(authorization)) {
        SyncServiceReply(200, Json.encodeToString(pairing.identity))
    } else {
        SyncServiceReply(401, "Pairing code not accepted. Open pairing on the computer and try again.")
    }

    /** Authenticates, validates and merges one request; invalid or unauthorized batches never reach storage. */
    suspend fun sync(authorization: String?, body: String): SyncServiceReply {
        if (!pairing.acceptsSync(authorization)) return SyncServiceReply(401, "Pair again with the computer.")
        if (body.encodeToByteArray().size >
            SyncJson.MAX_MESSAGE_BYTES
        ) {
            return SyncServiceReply(413, "Sync is too large.")
        }
        val request = when (val decoded = SyncJson.decodeRequest(body)) {
            is SyncDecode.Valid -> decoded.value
            SyncDecode.Invalid -> return SyncServiceReply(400, "Invalid sync request.")
            SyncDecode.UnsupportedVersion -> return SyncServiceReply(400, "Update both apps to the same version.")
        }
        if (request.databaseId !=
            pairing.identity.databaseId
        ) {
            return SyncServiceReply(409, "Pair again with the computer.")
        }
        return try {
            val batch = repository.exchange(request.changes, request.since)
            SyncServiceReply(
                200,
                SyncJson.encodeReply(SyncReply(pairing.identity.databaseId, batch.through, batch.changes)),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SyncServiceReply(503, "Sync is not available. Try again shortly.")
        }
    }
}
