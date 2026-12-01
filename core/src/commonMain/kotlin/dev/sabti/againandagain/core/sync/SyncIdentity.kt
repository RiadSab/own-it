package dev.sabti.againandagain.core.sync

import kotlinx.serialization.Serializable

/** The persistent identity and random bearer secret of one desktop database. Never sent without authentication. */
@Serializable
data class SyncIdentity(val databaseId: String, val secret: String)
