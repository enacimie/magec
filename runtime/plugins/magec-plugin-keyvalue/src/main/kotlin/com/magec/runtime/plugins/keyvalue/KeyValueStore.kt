package com.magec.runtime.plugins.keyvalue

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Backend de persistencia del almacén clave→valor.
 *
 * Se abstrae para poder testear toda la lógica del store en JVM sin Android.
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
 * Almacén persistente clave→valor con estado observable (estilo TinyDB).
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

    /** true si la clave existía y se eliminó. */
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
