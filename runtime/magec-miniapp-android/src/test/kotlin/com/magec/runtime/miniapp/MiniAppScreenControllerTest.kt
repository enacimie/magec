package com.magec.runtime.miniapp

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * Tests del controlador de pantallas de mini-apps.
 *
 * Covers the Compose host logic without UI: listRows, resolution of
 * registros, guardado/borrado y errores de pantallas sin entidad.
 */
class MiniAppScreenControllerTest {

    @TempDir
    lateinit var tempDir: Path

    private lateinit var controller: MiniAppScreenController
    private lateinit var interpreter: MiniAppInterpreter
    private lateinit var dataStore: MiniAppDataStore

    private val miniAppId = "com.example.notes"
    private val installRoot = { File(tempDir.toFile(), "installed") }

    @BeforeEach
    fun setup() {
        interpreter = MiniAppInterpreter(installRoot())
        dataStore = MiniAppDataStore(installRoot())
        controller = MiniAppScreenController(interpreter, dataStore)

        val screensDir = File(File(installRoot(), miniAppId), "screens")
        screensDir.mkdirs()

        File(screensDir, "home.yaml").writeText(
            """
            type: list
            entity: Note
            label: Notes
            items:
              title: title
              subtitle: body
            """.trimIndent()
        )
        File(screensDir, "edit.yaml").writeText(
            """
            type: form
            entity: Note
            fields: [title, body]
            """.trimIndent()
        )
        File(screensDir, "detail.yaml").writeText(
            """
            type: detail
            entity: Note
            fields: [title, body]
            """.trimIndent()
        )
        File(screensDir, "orphan.yaml").writeText("type: form\nfields: [title]")
    }

    @Test
    fun `loadScreen delegates to interpreter`() {
        val screen = controller.loadScreen(miniAppId, "home")

        assertEquals(MiniAppScreenType.LIST, screen.type)
        assertEquals("Notes", screen.label)
    }

    @Test
    fun `listRows resolves title and subtitle from records`() {
        dataStore.save(miniAppId, "Note", buildJsonObject {
            put("title", "Buy milk")
            put("body", "2 liters")
        })
        dataStore.save(miniAppId, "Note", buildJsonObject {
            put("title", "Call mom")
            put("body", "Sunday")
        })

        val rows = controller.listRows(miniAppId, controller.loadScreen(miniAppId, "home"))

        assertEquals(2, rows.size)
        val milk = rows.find { it.title == "Buy milk" }!!
        assertEquals("2 liters", milk.subtitle)
        assertTrue(milk.id.isNotBlank())
    }

    @Test
    fun `listRows without entity returns empty`() {
        val screen = controller.loadScreen(miniAppId, "orphan")
        // orphan is a form with no entity — list of it should be empty
        val rows = controller.listRows(miniAppId, screen)

        assertTrue(rows.isEmpty())
    }

    @Test
    fun `record returns saved record by id`() {
        val saved = dataStore.save(miniAppId, "Note", buildJsonObject { put("title", "First") })

        val screen = controller.loadScreen(miniAppId, "detail")
        val record = controller.record(miniAppId, screen, saved["id"]!!.toString().trim('"'))

        assertEquals("First", record!!["title"]!!.toString().trim('"'))
    }

    @Test
    fun `record returns null for missing id or null id`() {
        val screen = controller.loadScreen(miniAppId, "detail")

        assertNull(controller.record(miniAppId, screen, "missing"))
        assertNull(controller.record(miniAppId, screen, null))
    }

    @Test
    fun `fieldValues maps screen fields to record values`() {
        val saved = dataStore.save(miniAppId, "Note", buildJsonObject {
            put("title", "T")
            put("body", "B")
        })

        val screen = controller.loadScreen(miniAppId, "detail")
        val fields = controller.fieldValues(screen, saved)

        assertEquals(listOf("title" to "T", "body" to "B"), fields)
    }

    @Test
    fun `fieldValues with null record returns empty strings`() {
        val screen = controller.loadScreen(miniAppId, "detail")

        val fields = controller.fieldValues(screen, null)

        assertEquals(listOf("title" to "", "body" to ""), fields)
    }

    @Test
    fun `fieldValues skips embedded components keeping order`() {
        File(File(File(installRoot(), miniAppId), "screens"), "mixed.yaml").writeText(
            """
            type: form
            entity: Note
            fields:
              - title
              - component: {plugin: palette, component: swatches, props: {field: color}}
              - body
            """.trimIndent()
        )
        val saved = dataStore.save(miniAppId, "Note", buildJsonObject {
            put("title", "T")
            put("body", "B")
            put("color", "#FF0000")
        })

        val screen = controller.loadScreen(miniAppId, "mixed")
        assertEquals(listOf("title", "body"), screen.fieldNames)
        assertEquals(1, screen.fieldComponents.size)

        val fields = controller.fieldValues(screen, saved)
        assertEquals(listOf("title" to "T", "body" to "B"), fields)
    }

    @Test
    fun `saveRecord creates new record`() {
        val screen = controller.loadScreen(miniAppId, "edit")

        val saved = controller.saveRecord(miniAppId, screen, mapOf("title" to "New", "body" to "Body"))

        assertEquals("New", saved["title"]!!.toString().trim('"'))
        assertEquals(1, controller.recordCount(miniAppId, screen))
    }

    @Test
    fun `saveRecord with recordId updates in place`() {
        val screen = controller.loadScreen(miniAppId, "edit")
        val created = controller.saveRecord(miniAppId, screen, mapOf("title" to "Old", "body" to "B"))
        val id = created["id"]!!.toString().trim('"')

        controller.saveRecord(miniAppId, screen, mapOf("title" to "Updated", "body" to "B2"), recordId = id)

        assertEquals(1, controller.recordCount(miniAppId, screen))
        assertEquals(
            "Updated",
            controller.record(miniAppId, screen, id)!!["title"]!!.toString().trim('"')
        )
    }

    @Test
    fun `saveRecord on screen without entity fails loudly`() {
        val screen = controller.loadScreen(miniAppId, "orphan")

        val error = assertThrows(MiniAppException::class.java) {
            controller.saveRecord(miniAppId, screen, mapOf("title" to "X"))
        }
        assertTrue(error.message!!.contains("no entity"))
    }

    @Test
    fun `deleteRecord removes record`() {
        val screen = controller.loadScreen(miniAppId, "edit")
        val created = controller.saveRecord(miniAppId, screen, mapOf("title" to "Doomed"))
        val id = created["id"]!!.toString().trim('"')

        assertTrue(controller.deleteRecord(miniAppId, screen, id))
        assertEquals(0, controller.recordCount(miniAppId, screen))
    }

    @Test
    fun `recordCount reflects saved records`() {
        val screen = controller.loadScreen(miniAppId, "home")

        assertEquals(0, controller.recordCount(miniAppId, screen))
        dataStore.save(miniAppId, "Note", buildJsonObject { put("title", "One") })
        assertEquals(1, controller.recordCount(miniAppId, screen))
    }

    @Test
    fun `list search sort and image are applied, not ignored (P8)`() {
        File(File(installRoot(), miniAppId), "screens/list2.yaml").writeText(
            """
            type: list
            entity: Task
            search: [title, body]
            sort: "title desc"
            items: {title: title, subtitle: body, image: img}
            """.trimIndent()
        )
        dataStore.save(miniAppId, "Task", buildJsonObject {
            put("title", "Alpha"); put("body", "uno"); put("img", "content://x/1")
        })
        dataStore.save(miniAppId, "Task", buildJsonObject {
            put("title", "Beta"); put("body", "alpha-adjacent")
        })
        val screen = controller.loadScreen(miniAppId, "list2")

        // Sin query: orden sort desc.
        val all = controller.listRows(miniAppId, screen)
        assertEquals(listOf("Beta", "Alpha"), all.map { it.title })
        // image solo cuando el registro la trae.
        assertEquals("content://x/1", all.first { it.title == "Alpha" }.image)
        assertTrue(all.first { it.title == "Beta" }.image.isNullOrEmpty())

        // Query sobre campos search (incluye body).
        val filtered = controller.listRows(miniAppId, screen, "ALPHA")
        assertEquals(2, filtered.size, "title 'Alpha' y body 'alpha-adjacent' coinciden")
        val onlyBody = controller.listRows(miniAppId, screen, "uno")
        assertEquals(listOf("Alpha"), onlyBody.map { it.title })
    }

    @Test
    fun `mini-app settings persist across reloads (P8)`() {
        assertEquals(emptyMap<String, String>(), controller.settingsValues(miniAppId))

        controller.saveSettings(miniAppId, mapOf("nombre" to "Ana", "idioma" to "es"))
        val reloaded = controller.settingsValues(miniAppId)
        assertEquals("Ana", reloaded["nombre"])
        assertEquals("es", reloaded["idioma"])

        // Sobrescritura: no se acumulan registros.
        controller.saveSettings(miniAppId, mapOf("nombre" to "Ana B"))
        assertEquals("Ana B", controller.settingsValues(miniAppId)["nombre"])
        assertEquals("", controller.settingsValues(miniAppId).getOrDefault("idioma", ""))
    }
}
