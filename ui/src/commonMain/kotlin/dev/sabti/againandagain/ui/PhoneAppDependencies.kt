package dev.sabti.againandagain.ui

import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.sync.KtorSyncTransport
import dev.sabti.againandagain.core.sync.PhoneSync
import dev.sabti.againandagain.core.sync.SyncSettings
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Connects the shared phone screens and sync to one local wheel database. */
fun phoneAppDependencies(
    database: WheelDatabase,
    databaseDispatcher: CoroutineDispatcher,
    utcOffset: () -> Duration,
): AppDependencies {
    val repository = CardRepository(database, databaseDispatcher)
    val settings = SettingRepository(database, databaseDispatcher)
    return AppDependencies(
        wheel = RevisionWheel(repository, settings, Clock.System),
        refreshSignals = merge(everyInterval(1.minutes), repository.changes.drop(1).map { Unit }),
        utcOffset = utcOffset,
        phoneSync = PhoneSync(repository, SyncSettings(settings), KtorSyncTransport(), Clock.System),
    )
}
