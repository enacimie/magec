package com.magec.runtime.plugin

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Bridge for plugin screens to return a value to the screen that opened them.
 *
 * A plugin screen that produces a result calls [put] with its canonical route
 * (for example `"camera/capture"`) and the value. The caller — generated from
 * a `navigate` action with `resultField` — observes [flow], stores the value
 * into its field and [clear]s the entry, so the value is consumed exactly once.
 *
 * Process-wide and single-user: the app has one navigation stack, so a key is
 * written right before popping back and read immediately by the caller.
 */
object PluginResults {

    private val _flow = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Current results, keyed by the plugin screen's canonical route. */
    val flow: StateFlow<Map<String, String>> = _flow.asStateFlow()

    /** Publishes (or replaces) the result for [key]. */
    fun put(key: String, value: String) {
        _flow.update { it + (key to value) }
    }

    /** Removes the result for [key] once the caller has consumed it. */
    fun clear(key: String) {
        _flow.update { it - key }
    }

    /** Current value for [key], if any (for tests and non-Compose callers). */
    fun value(key: String): String? = _flow.value[key]
}