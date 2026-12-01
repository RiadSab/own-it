package dev.sabti.againandagain.ui

import dev.sabti.againandagain.core.sync.PhoneSync
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

/**
 * What the screens need from the platform.
 *
 * @property refreshSignals emits when the screens should reload, for example after another process saved a card,
 * or once a minute so that cards become due on time.
 * @property utcOffset the current offset of the user's time zone from UTC.
 */
data class AppDependencies(
    val wheel: RevisionWheel,
    val refreshSignals: Flow<Unit>,
    val utcOffset: () -> Duration,
    val phoneSync: PhoneSync? = null,
)
