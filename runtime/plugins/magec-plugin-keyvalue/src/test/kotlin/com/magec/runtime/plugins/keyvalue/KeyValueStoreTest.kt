package com.magec.runtime.plugins.keyvalue

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KeyValueStoreTest {

    private fun store(initial: Map<String, String> = emptyMap()) =
        KeyValueStore(InMemoryKeyValueBackend(initial))

    @Test
    fun `starts empty`() {
        val store = store()
        assertEquals(emptyMap<String, String>(), store.entries.value)
        assertNull(store.get("nope"))
    }

    @Test
    fun `seeds from backend`() {
        val store = store(mapOf("score" to "10"))
        assertEquals("10", store.get("score"))
    }

    @Test
    fun `set stores and exposes value`() {
        val store = store()
        store.set("score", "42")
        assertEquals("42", store.get("score"))
        assertEquals(mapOf("score" to "42"), store.entries.value)
    }

    @Test
    fun `set overwrites existing key`() {
        val store = store()
        store.set("score", "1")
        store.set("score", "2")
        assertEquals("2", store.get("score"))
        assertEquals(1, store.entries.value.size)
    }

    @Test
    fun `set rejects blank keys`() {
        val store = store()
        val error = runCatching { store.set("  ", "x") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertEquals(emptyMap<String, String>(), store.entries.value)
    }

    @Test
    fun `remove deletes and reports existence`() {
        val store = store(mapOf("a" to "1", "b" to "2"))
        assertTrue(store.remove("a"))
        assertFalse(store.remove("a"))
        assertEquals(mapOf("b" to "2"), store.entries.value)
    }

    @Test
    fun `clearAll empties the store`() {
        val store = store(mapOf("a" to "1", "b" to "2"))
        store.clearAll()
        assertEquals(emptyMap<String, String>(), store.entries.value)
    }

    @Test
    fun `mutations persist to backend`() {
        val backend = InMemoryKeyValueBackend()
        val store = KeyValueStore(backend)
        store.set("k1", "v1")
        store.set("k2", "v2")
        store.remove("k1")

        // Un store nuevo sobre el mismo backend ve el estado persistido.
        val reopened = KeyValueStore(backend)
        assertEquals(mapOf("k2" to "v2"), reopened.entries.value)
    }

    @Test
    fun `flow reflects latest value on each mutation`() {
        val store = store()
        store.set("x", "1")
        assertEquals("1", store.entries.value["x"])
        store.set("x", "2")
        assertEquals("2", store.entries.value["x"])
        store.clearAll()
        assertEquals(emptyMap<String, String>(), store.entries.value)
    }
}
