package dev.sabti.againandagain.core.storage

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Watches the database file for changes made by other processes by reading `PRAGMA data_version` every
 * [interval] (D-039).
 *
 * SQLite changes that value whenever another connection commits, but only compared with an earlier value read
 * on the same connection, so the watcher keeps one connection of its own for as long as the flow is collected.
 *
 * @param dispatcher where the blocking database calls run, usually `Dispatchers.IO`.
 */
class DataVersionWatcher(
    private val databaseFile: Path,
    private val dispatcher: CoroutineDispatcher,
    private val interval: Duration = DEFAULT_INTERVAL,
) : ExternalChanges {
    override val changes: Flow<Unit> = flow {
        DriverManager.getConnection("jdbc:sqlite:${databaseFile.toAbsolutePath()}").use { connection ->
            var last = connection.dataVersion()
            while (true) {
                delay(interval)
                val current = connection.dataVersion()
                if (current != last) {
                    last = current
                    emit(Unit)
                }
            }
        }
    }.flowOn(dispatcher)

    private fun Connection.dataVersion(): Long = createStatement().use { statement ->
        statement.executeQuery("PRAGMA data_version").use { result -> result.getLong(1) }
    }

    companion object {
        /** How often the watcher looks for changes: a card saved from a chat appears within this time. */
        val DEFAULT_INTERVAL: Duration = 2.seconds
    }
}
