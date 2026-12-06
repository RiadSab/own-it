package dev.sabti.againandagain.core.storage

import java.io.File

/**
 * Renames the phone's database [legacy] and its journal files to [target], when [target] does not exist yet (D-095).
 * It runs before the database opens, while no connection uses either file. Returns whether the wheel was moved.
 */
fun moveLegacyDatabaseFiles(legacy: File, target: File): Boolean {
    if (target.exists() || !legacy.isFile) return false
    if (!legacy.renameTo(target)) return false
    JOURNAL_SUFFIXES.forEach { suffix ->
        File(legacy.path + suffix).takeIf { it.exists() }?.renameTo(File(target.path + suffix))
    }
    return true
}

// The files SQLite keeps next to a database: the write-ahead log, its index and the rollback journal.
private val JOURNAL_SUFFIXES = listOf("-wal", "-shm", "-journal")
