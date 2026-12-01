package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.SettingRepository
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

/** Device-local sync configuration, kept out of the card protocol (D-053). */
class SyncSettings(private val settings: SettingRepository) {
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
            settings.saveLocalValue("sync_desktop_identity", Json.encodeToString(it))
        }
    }
}
