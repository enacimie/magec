package com.magec.runtime.miniapp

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
 * Tests del intérprete de pantallas de mini-apps.
 *
 * Escribe archivos YAML reales en disco y verifica carga, parseo,
 * descubrimiento de pantallas, caché e invalidación.
 */
class MiniAppInterpreterTest {

    @TempDir
    lateinit var tempDir: Path

    private lateinit var installRoot: File
    private lateinit var interpreter: MiniAppInterpreter

    private val miniAppId = "com.example.notes"

    @BeforeEach
    fun setup() {
        installRoot = File(tempDir.toFile(), "installed")
        interpreter = MiniAppInterpreter(installRoot)
        screensDir().mkdirs()
    }

    private fun screensDir() = File(File(installRoot, miniAppId), "screens")

    private fun writeScreen(id: String, yaml: String) {
        File(screensDir(), "$id.yaml").writeText(yaml)
    }

    @Test
    fun `load parses actions, plugin screens and web url`() {
        writeScreen(
            "home",
            """
            type: list
            entity: Nota
            label: Notas
            detail: detalle
            actions:
              - type: navigate
                label: Nueva nota
                route: form
              - type: call
                label: Dictar
                plugin: speech
                action: listen
                params:
                  language: es
                onSuccess:
                  - type: set
                    field: title
                    value: "${'$'}{result.text}"
            """.trimIndent()
        )
        writeScreen(
            "chat",
            """
            type: plugin
            plugin: openai
            screen: chat
            params:
              system: "Responde en una frase"
            """.trimIndent()
        )
        writeScreen(
            "web",
            """
            type: web
            label: Ayuda
            url: https://example.com/ayuda
            """.trimIndent()
        )

        val home = interpreter.load(miniAppId, "home")
        assertEquals("detalle", home.detail)
        assertEquals(2, home.actions.size)
        val call = home.actions[1]
        assertEquals(MiniAppActionType.CALL, call.type)
        assertEquals("speech", call.plugin)
        assertEquals("es", call.params["language"])
        assertEquals(1, call.onSuccess.size)
        assertEquals("title", call.onSuccess.first().field)
        assertEquals("${'$'}{result.text}", call.onSuccess.first().value)

        val chat = interpreter.load(miniAppId, "chat")
        assertEquals(MiniAppScreenType.PLUGIN, chat.type)
        assertEquals("openai", chat.plugin)
        assertEquals("chat", chat.screen)
        assertEquals("Responde en una frase", chat.params["system"])

        val web = interpreter.load(miniAppId, "web")
        assertEquals(MiniAppScreenType.WEB, web.type)
        assertEquals("https://example.com/ayuda", web.url)
    }

    @Test
    fun `load parses list screen`() {
        writeScreen(
            "home",
            """
            type: list
            entity: Note
            label: Notes
            sort: title asc
            search: [title, body]
            items:
              title: title
              subtitle: body
            """.trimIndent()
        )

        val screen = interpreter.load(miniAppId, "home")

        assertEquals(MiniAppScreenType.LIST, screen.type)
        assertEquals("Note", screen.entity)
        assertEquals("Notes", screen.label)
        assertEquals("title asc", screen.sort)
        assertEquals(listOf("title", "body"), screen.search)
        assertEquals("title", screen.items?.title)
        assertEquals("body", screen.items?.subtitle)
    }

    @Test
    fun `load parses form screen with layout`() {
        writeScreen(
            "form",
            """
            type: form
            entity: Note
            fields: [title, body]
            layout: grid
            """.trimIndent()
        )

        val screen = interpreter.load(miniAppId, "form")

        assertEquals(MiniAppScreenType.FORM, screen.type)
        assertEquals(
            listOf(MiniAppField.Field("title"), MiniAppField.Field("body")),
            screen.fields,
        )
        assertEquals(listOf("title", "body"), screen.fieldNames)
        assertEquals(MiniAppFormLayout.GRID, screen.layout)
    }

    @Test
    fun `load parses mixed fields with an embedded component`() {
        writeScreen(
            "form",
            """
            type: form
            entity: Note
            fields:
              - title
              - component: {plugin: palette, component: swatches, props: {field: color, columns: "2"}}
            """.trimIndent()
        )

        val screen = interpreter.load(miniAppId, "form")

        assertEquals(
            listOf(MiniAppField.Field("title")),
            screen.fields.filterIsInstance<MiniAppField.Field>(),
        )
        assertEquals(listOf("title"), screen.fieldNames)
        val components = screen.fieldComponents
        assertEquals(1, components.size)
        assertEquals("palette", components[0].plugin)
        assertEquals("swatches", components[0].component)
        assertEquals(
            mapOf("field" to "color", "columns" to "2"),
            components[0].props,
        )
        assertEquals("palette/swatches", components[0].fullId())
    }

    @Test
    fun `load parses wizard steps`() {
        writeScreen(
            "wizard",
            """
            type: wizard
            entity: Note
            steps:
              Step one: [title]
              Step two: [body]
            """.trimIndent()
        )

        val screen = interpreter.load(miniAppId, "wizard")

        assertEquals(MiniAppScreenType.WIZARD, screen.type)
        assertEquals(listOf("title"), screen.steps["Step one"])
        assertEquals(listOf("body"), screen.steps["Step two"])
    }

    @Test
    fun `unknown screen throws`() {
        val error = assertThrows(MiniAppException::class.java) {
            interpreter.load(miniAppId, "missing")
        }
        assertTrue(error.message!!.contains("Screen not found"))
    }

    @Test
    fun `invalid yaml throws actionable error`() {
        writeScreen("broken", "type: [not a screen]")

        val error = assertThrows(MiniAppException::class.java) {
            interpreter.load(miniAppId, "broken")
        }
        assertTrue(error.message!!.contains("Invalid screen YAML"))
    }

    @Test
    fun `unknown screen type throws`() {
        writeScreen("weird", "type: spaceship")

        assertThrows(MiniAppException::class.java) {
            interpreter.load(miniAppId, "weird")
        }
    }

    @Test
    fun `unknown fields are tolerated`() {
        writeScreen(
            "future",
            """
            type: list
            entity: Note
            some_future_field: 42
            """.trimIndent()
        )

        val screen = interpreter.load(miniAppId, "future")

        assertEquals(MiniAppScreenType.LIST, screen.type)
    }

    @Test
    fun `list screens returns sorted yaml ids`() {
        writeScreen("b", "type: list")
        writeScreen("a", "type: detail")
        File(screensDir(), "notes.txt").writeText("ignored")

        assertEquals(listOf("a", "b"), interpreter.listScreens(miniAppId))
    }

    @Test
    fun `list screens of unknown miniapp is empty`() {
        assertTrue(interpreter.listScreens("com.example.ghost").isEmpty())
    }

    @Test
    fun `cache serves repeated loads and clearCache invalidates`() {
        writeScreen("home", "type: list\nentity: Note")

        val first = interpreter.load(miniAppId, "home")

        // Rewrite the file; cached value must still be served
        writeScreen("home", "type: detail\nentity: Other")
        val cached = interpreter.load(miniAppId, "home")
        assertEquals(first.type, cached.type)

        // After invalidation, fresh content is read
        interpreter.clearCache(miniAppId)
        val fresh = interpreter.load(miniAppId, "home")
        assertEquals(MiniAppScreenType.DETAIL, fresh.type)
        assertEquals("Other", fresh.entity)
    }

    @Test
    fun `clearCache without argument clears everything`() {
        writeScreen("home", "type: list")
        interpreter.load(miniAppId, "home")

        interpreter.clearCache()

        // No direct cache introspection: verify a rewrite is picked up
        writeScreen("home", "type: form")
        assertEquals(MiniAppScreenType.FORM, interpreter.load(miniAppId, "home").type)
    }

    @Test
    fun `defaults are applied when optional fields missing`() {
        writeScreen("minimal", "type: settings")

        val screen = interpreter.load(miniAppId, "minimal")

        assertEquals(MiniAppScreenType.SETTINGS, screen.type)
        assertNull(screen.entity)
        assertTrue(screen.fields.isEmpty())
        assertTrue(screen.search.isEmpty())
        assertEquals(MiniAppFormLayout.VERTICAL, screen.layout)
    }

    @Test
    fun `screen id with traversal is rejected`() {
        writeScreen("home", "type: list")

        // screenId llega de rutas/argumentos: no puede escapar de screens/.
        listOf("../secret", "..\\secret", "a/b", "..").forEach { evil ->
            assertThrows(MiniAppException::class.java) {
                interpreter.load(miniAppId, evil)
            }
        }
    }
}
