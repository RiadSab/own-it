package dev.sabti.againandagain.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration

/** Emits once every [interval], so that a screen notices cards becoming due as time passes. */
fun everyInterval(interval: Duration): Flow<Unit> = flow {
    while (true) {
        delay(interval)
        emit(Unit)
    }
}
