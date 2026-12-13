package com.magec.runtime.plugins.keyvalue

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistence backend of the key-value store.
 *
 * It is abstracted so the whole store logic can be tested on the JVM without Android.
 */
interface KeyValueBackend {
    fun readAll(): Map<String, String>
    fun writeAll(values: Map<String, String>)
}

/** Backend en memoria (tests y previews). */
class InMemoryKeyValueBackend(initial: Map<String, String> = emptyMap()) : KeyValueBackend {
    private var values: Map<String, String> = initial.toMap()
    override fun readAll(): Map<String, String> = values
    override fun writeAll(values: Map<String, String>) {
        this.values = values.toMap()
    }
}

/**
 * Persistent key-value store with observable state (TinyDB style).
 *
 * Los valores se guardan como texto (JSON opcional); la app decide el
 * formato. Todas las mutaciones actualizan el [entries] StateFlow y
 * persisten en el backend.
 */
class KeyValueStore(private val backend: KeyValueBackend) {

    private val _entries = MutableStateFlow(backend.readAll())
    val entries: StateFlow<Map<String, String>> = _entries.asStateFlow()

    fun get(key: String): String? = _entries.value[key]

    fun set(key: String, value: String) {
        require(key.isNotBlank()) { "KeyValueStore.set requires a non-blank key" }
        mutate { it + (key to value) }
    }

    /** true when the key existed and was removed. */
    fun remove(key: String): Boolean {
        if (!_entries.value.containsKey(key)) return false
        mutate { it - key }
        return true
    }

    fun clearAll() {
        mutate { emptyMap() }
    }

    private fun mutate(transform: (Map<String, String>) -> Map<String, String>) {
        val next = transform(_entries.value)
        _entries.value = next
        backend.writeAll(next)
    }
}
