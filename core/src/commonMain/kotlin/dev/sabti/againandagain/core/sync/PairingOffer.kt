package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.AppInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A QR payload containing the computer's local addresses, its authenticated pairing identity (D-051) and the
 * fingerprint of its HTTPS certificate, which the phone pins (D-085).
 */
@Serializable
data class PairingOffer(
    val addresses: List<String>,
    val identity: SyncIdentity,
    val certificateSha256: String,
    val app: String = AppInfo.TECHNICAL_NAME,
    val version: Int = 2,
    val relay: RelayRoute? = null,
) {
    /** Encodes the QR payload. The bearer secret belongs only in the QR code and local settings. */
    fun toJson(): String = Json.encodeToString(this)

    companion object {
        /** Rejects QR codes for other apps, unsupported protocols, invalid addresses or missing credentials. */
        fun decode(text: String): SyncDecode<PairingOffer> = try {
            if (text.length > 8192) {
                SyncDecode.Invalid
            } else {
                val offer = Json.decodeFromString<PairingOffer>(text)
                when {
                    offer.version !in 2..3 -> SyncDecode.UnsupportedVersion

                    // A desktop of an earlier version still names the app with its legacy name (D-095).
                    offer.app !in ACCEPTED_APPS ||
                        (offer.version == 2 && (offer.addresses.isEmpty() || offer.relay != null)) ||
                        (offer.version == 3 && offer.relay?.isValid() != true) ||
                        offer.addresses.any { normalizeSyncAddress(it) == null } ||
                        offer.identity.databaseId.isBlank() || offer.identity.secret.length < 32 ||
                        !isCertificateFingerprint(offer.certificateSha256) -> SyncDecode.Invalid

                    else -> SyncDecode.Valid(offer)
                }
            }
        } catch (_: IllegalArgumentException) {
            SyncDecode.Invalid
        }
    }
}

/**
 * Normalizes a typed IPv4 address or localhost with an explicit port into the HTTPS address of the sync server
 * (D-085), without a path. A typed `http://` is upgraded, since the server only speaks HTTPS.
 */
fun normalizeSyncAddress(text: String): String? {
    val value = text.trim().removePrefix("https://").removePrefix("http://").removeSuffix("/").let { "https://$it" }
    val match =
        Regex("^https://(localhost|(?:[0-9]{1,3}\\.){3}[0-9]{1,3}):([0-9]{1,5})$").matchEntire(value) ?: return null
    val host = match.groupValues[1]
    if (host != "localhost" && host.split('.').any { (it.toIntOrNull() ?: 256) !in 0..255 }) return null
    if (match.groupValues[2].toInt() !in 1..65535) return null
    return value
}

private val ACCEPTED_APPS = setOf(AppInfo.TECHNICAL_NAME, AppInfo.LEGACY_TECHNICAL_NAME)
