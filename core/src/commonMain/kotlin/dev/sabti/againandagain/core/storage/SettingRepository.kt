package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.Scheduler
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Stores the settings that every process shares, such as the join delay (D-038).
 *
 * @param dispatcher where the blocking database calls run, usually `Dispatchers.IO`.
 */
class SettingRepository(database: WheelDatabase, private val dispatcher: CoroutineDispatcher) {
    private val queries = database.settingQueries

    /** Returns the stored join delay, or [Scheduler.DEFAULT_JOIN_DELAY] when none is stored or it cannot be read. */
    suspend fun joinDelay(): Duration = withContext(dispatcher) {
        queries.selectSetting(JOIN_DELAY_KEY).executeAsOneOrNull()
            ?.toLongOrNull()
            ?.milliseconds
            ?: Scheduler.DEFAULT_JOIN_DELAY
    }

    /** Stores the join delay, in milliseconds. */
    suspend fun saveJoinDelay(delay: Duration) {
        withContext(dispatcher) {
            queries.saveSetting(key = JOIN_DELAY_KEY, value_ = delay.inWholeMilliseconds.toString())
        }
    }

    private companion object {
        const val JOIN_DELAY_KEY = "join_delay_millis"
    }
}
