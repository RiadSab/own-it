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
                normalizeSyncAddress(it.address) == it.address && isCertificateFingerprint(it.certificateSha256) &&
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
