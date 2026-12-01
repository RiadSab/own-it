package dev.sabti.againandagain.core.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Tells when another process changed the database, such as the MCP server saving a card from a chat (D-039).
 *
 * The app reloads its cards on each signal. Changes the app makes itself do not need a signal.
 */
interface ExternalChanges {
    /** Emits once after each change made by another process. */
    val changes: Flow<Unit>

    companion object {
        /** For a database that no other process writes to, such as the one on a phone. */
        val NONE: ExternalChanges = object : ExternalChanges {
            override val changes: Flow<Unit> = emptyFlow()
        }
    }
}
