package com.magec.runtime.plugins.timer

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Shared periodic ticker: emits `{t}` (epoch millis) every [intervalMs].
 * Cold until shared: the plugin exposes it with WhileSubscribed, so it
 * only runs while some screen subscribes (never in the background).
 * Use the subscription `throttleMs` for the actual pace (e.g. poll every
 * 3 s with `throttleMs: "3000"`).
 */
object TimerTicks {

    /** Base pace in ms (sampling happens at subscription). */
    const val BASE_INTERVAL_MS = 250L

    fun flow(intervalMs: Long = BASE_INTERVAL_MS): Flow<Map<String, Any?>> = flow {
        require(intervalMs > 0) { "timer interval must be positive" }
        while (true) {
            emit(mapOf("t" to System.currentTimeMillis()))
            delay(intervalMs)
        }
    }
}
