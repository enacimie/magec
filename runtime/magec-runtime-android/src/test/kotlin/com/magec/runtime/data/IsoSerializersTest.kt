package com.magec.runtime.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/**
 * ISO serializers (T19): the REST wire is ISO-8601 and must match what
 * the DSL produces/consumes (date `parse`, SEL `today`).
 */
class IsoSerializersTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `local date round-trips as ISO string`() {
        val encoded = json.encodeToString(IsoLocalDateSerializer, LocalDate.of(2026, 12, 11))
        assertEquals("\"2026-12-11\"", encoded)
        assertEquals(LocalDate.parse("2026-12-11"), json.decodeFromString(IsoLocalDateSerializer, "\"2026-12-11\""))
    }

    @Test
    fun `local time round-trips as ISO string`() {
        val encoded = json.encodeToString(IsoLocalTimeSerializer, LocalTime.of(8, 30))
        assertEquals("\"08:30\"", encoded)
        assertEquals(LocalTime.of(8, 30), json.decodeFromString(IsoLocalTimeSerializer, "\"08:30\""))
    }

    @Test
    fun `instant round-trips as ISO string`() {
        val i = Instant.parse("2026-12-11T10:15:30Z")
        assertEquals("\"2026-12-11T10:15:30Z\"", json.encodeToString(IsoInstantSerializer, i))
        assertEquals(i, json.decodeFromString(IsoInstantSerializer, "\"2026-12-11T10:15:30Z\""))
    }

    @Test
    fun `malformed values fail loud, never silently zero`() {
        assertThrows(IllegalArgumentException::class.java) {
            json.decodeFromString(IsoLocalDateSerializer, "\"no-es-fecha\"")
        }
        assertThrows(IllegalArgumentException::class.java) {
            json.decodeFromString(IsoInstantSerializer, "\"12/11/2026\"")
        }
        assertThrows(IllegalArgumentException::class.java) {
            json.decodeFromString(IsoLocalTimeSerializer, "\"veintiocho\"")
        }
    }
}
