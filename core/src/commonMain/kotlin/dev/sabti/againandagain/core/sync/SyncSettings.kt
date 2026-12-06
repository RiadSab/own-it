package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.SettingRepository
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

/** Device-local sync configuration, kept out of the card protocol (D-053). */
class SyncSettings(private val settings: SettingRepository) {
    /** Loads the phone's saved computer and checkpoints, or asks for pairing when configuration is unreadable. */
    suspend fun phonePairing(): PhonePairing? {
        val text = settings.localValue("sync_phone_pairing") ?: return null
        return try {
            Json.decodeFromString<PhonePairing>(text).takeIf {
                (normalizeSyncAddress(it.address) == it.address || (it.address.isEmpty() && it.relay != null)) &&
                    (it.relay == null || it.relay.isValid()) &&
                    it.alternatives.all { address -> normalizeSyncAddress(address) == address } &&
                    isCertificateFingerprint(it.certificateSha256) &&
                    it.identity.databaseId.isNotBlank() &&
                    it.identity.secret.length >= 32 && it.sentThrough >= 0 && it.receivedThrough >= 0
            }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** Persists both acknowledged cursors together after received changes have been stored. */
    suspend fun savePhonePairing(pairing: PhonePairing) {
        settings.saveLocalValue(key = "sync_phone_pairing", value = Json.encodeToString(pairing))
    }

    /** Saves the desktop-only registration and the separate phone attachment credential together. */
    suspend fun desktopRelayCredentials(create: () -> String): Pair<String, String> {
        val stored = settings.localValue("sync_desktop_relay").orEmpty().split(':')
        if (stored.size == 2 && stored.all { RelayWire.credential.matches(it) }) {
            return stored[0] to stored[1]
        }
        return rotateDesktopRelayCredentials(create)
    }

    /** Replaces both relay credentials, so phones paired before must scan a new QR code to use the relay (D-099). */
    suspend fun rotateDesktopRelayCredentials(create: () -> String): Pair<String, String> {
        val registration = create()
        val phone = create()
        settings.saveLocalValue("sync_desktop_relay", "$registration:$phone")
        return registration to phone
    }

    /**
     * Loads the desktop's HTTPS certificate in the platform's own encoding, creating it on first use or when the
     * stored one is no longer [isUsable], for example after it expired (D-085).
     */
    suspend fun desktopCertificate(create: () -> String, isUsable: (String) -> Boolean): String {
        settings.localValue("sync_desktop_certificate")?.takeIf(isUsable)?.let { return it }
        return create().also { settings.saveLocalValue(key = "sync_desktop_certificate", value = it) }
    }

    /** Loads the desktop identity, creating its secret with the platform's secure random generator on first use. */
    suspend fun desktopIdentity(newSecret: () -> String): SyncIdentity {
        val stored = settings.localValue("sync_desktop_identity")
        if (stored != null) {
            try {
                val identity = Json.decodeFromString<SyncIdentity>(stored)
                if (identity.databaseId.isNotBlank() && identity.secret.length >= 32) return identity
            } catch (_: IllegalArgumentException) {
                // Unreadable local settings require pairing again, while the cards stay intact.
            }
        }
        return SyncIdentity(Uuid.random().toString(), newSecret()).also {
            settings.saveLocalValue(key = "sync_desktop_identity", value = Json.encodeToString(it))
        }
    }
}
