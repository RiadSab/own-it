package dev.sabti.againandagain.core.sync

/** One exchange: changes from the phone, and the last desktop sequence the phone has received. */
data class SyncRequest(val databaseId: String, val since: Long = 0, val changes: CardChanges = CardChanges())

/** The desktop's changes after a merge, with the inclusive sequence through which they were read. */
data class SyncReply(val databaseId: String, val through: Long, val changes: CardChanges = CardChanges())

/** A database snapshot of changes strictly after a cursor, read through [through] in one transaction. */
data class ChangeBatch(val through: Long, val changes: CardChanges)

/** A decoded message or an expected protocol failure, before any database change is attempted. */
sealed interface SyncDecode<out T> {
    /** A message with a supported version and valid cards and cursors. */
    data class Valid<T>(val value: T) : SyncDecode<T>

    /** Malformed JSON, invalid domain values or an invalid cursor. */
    data object Invalid : SyncDecode<Nothing>

    /** A message from a different protocol version. */
    data object UnsupportedVersion : SyncDecode<Nothing>
}
