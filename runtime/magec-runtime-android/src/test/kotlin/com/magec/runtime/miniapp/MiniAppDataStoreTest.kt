package com.magec.runtime.miniapp

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * Tests del almacén de datos de mini-apps.
 *
 * Usa un directorio temporal real; verifica CRUD, IDs generados,
 * aislamiento entre mini-apps y entidades, y recuperación ante
 * ficheros corruptos.
 */
class MiniAppDataStoreTest {

    @TempDir
    lateinit var tempDir: Path

    private lateinit var store: MiniAppDataStore

    private val miniAppId = "com.example.notes"

    @BeforeEach
    fun setup() {
        store = MiniAppDataStore(File(tempDir.toFile(), "installed"))
    }

    private fun record(title: String, body: String? = null) = buildJsonObject {
        put("title", JsonPrimitive(title))
        if (body != null) put("body", JsonPrimitive(body))
    }

    @Test
    fun `save assigns id when missing and returns it`() {
        val saved = store.save(miniAppId, "Note", record("First"))

        assertNotNull(saved["id"])
        assertTrue(saved["id"]!!.jsonPrimitive.content.isNotBlank())
        assertEquals("First", saved["title"]!!.jsonPrimitive.content)
    }

    @Test
    fun `save then list returns records`() {
        store.save(miniAppId, "Note", record("First"))
        store.save(miniAppId, "Note", record("Second"))

        val notes = store.list(miniAppId, "Note")

        assertEquals(2, notes.size)
        assertEquals(setOf("First", "Second"), notes.map { it["title"]!!.jsonPrimitive.content }.toSet())
    }

    @Test
    fun `save with existing id updates in place`() {
        val created = store.save(miniAppId, "Note", record("First"))
        val id = created["id"]!!.jsonPrimitive.content

        val updated = store.save(
            miniAppId, "Note",
            buildJsonObject {
                put("id", JsonPrimitive(id))
                put("title", JsonPrimitive("Updated"))
            }
        )

        assertEquals(id, updated["id"]!!.jsonPrimitive.content)
        assertEquals(1, store.count(miniAppId, "Note"))
        assertEquals("Updated", store.get(miniAppId, "Note", id)!!["title"]!!.jsonPrimitive.content)
    }

    @Test
    fun `get returns null for unknown id`() {
        store.save(miniAppId, "Note", record("First"))

        assertNull(store.get(miniAppId, "Note", "missing-id"))
    }

    @Test
    fun `delete removes record and reports existence`() {
        val created = store.save(miniAppId, "Note", record("First"))
        val id = created["id"]!!.jsonPrimitive.content

        assertTrue(store.delete(miniAppId, "Note", id))
        assertFalse(store.delete(miniAppId, "Note", id))
        assertEquals(0, store.count(miniAppId, "Note"))
    }

    @Test
    fun `entities are isolated within a miniapp`() {
        store.save(miniAppId, "Note", record("Note one"))
        store.save(miniAppId, "Task", record("Task one"))

        assertEquals(1, store.count(miniAppId, "Note"))
        assertEquals(1, store.count(miniAppId, "Task"))
        assertEquals("Note one", store.list(miniAppId, "Note")[0]["title"]!!.jsonPrimitive.content)
        assertEquals("Task one", store.list(miniAppId, "Task")[0]["title"]!!.jsonPrimitive.content)
    }

    @Test
    fun `miniapps are isolated from each other`() {
        store.save("com.example.a", "Note", record("A"))
        store.save("com.example.b", "Note", record("B"))

        assertEquals(1, store.count("com.example.a", "Note"))
        assertEquals(1, store.count("com.example.b", "Note"))
        assertEquals("A", store.list("com.example.a", "Note")[0]["title"]!!.jsonPrimitive.content)
    }

    @Test
    fun `clear removes all data of a miniapp`() {
        store.save(miniAppId, "Note", record("First"))
        store.save(miniAppId, "Task", record("Task"))

        store.clear(miniAppId)

        assertEquals(0, store.count(miniAppId, "Note"))
        assertEquals(0, store.count(miniAppId, "Task"))
    }

    @Test
    fun `corrupt data file is treated as empty and recovers`() {
        val dataFile = File(
            File(File(tempDir.toFile(), "installed"), miniAppId),
            "data/note.json"
        )
        dataFile.parentFile.mkdirs()
        dataFile.writeText("{not valid json]")

        assertTrue(store.list(miniAppId, "Note").isEmpty())

        store.save(miniAppId, "Note", record("Recovered"))
        assertEquals(1, store.count(miniAppId, "Note"))
    }

    @Test
    fun `empty entity list on first access`() {
        assertTrue(store.list(miniAppId, "NeverUsed").isEmpty())
        assertEquals(0, store.count(miniAppId, "NeverUsed"))
    }
}
