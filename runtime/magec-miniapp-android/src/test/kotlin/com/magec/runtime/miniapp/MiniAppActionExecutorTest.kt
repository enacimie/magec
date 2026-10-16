package com.magec.runtime.miniapp

import com.magec.runtime.plugin.ActionResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * Tests del ejecutor de acciones de mini-app: resolución de params,
 * encadenado `${result.x}`/`onSuccess`/`onError`, `set` en formulario y en
 * registro, y límite de profundidad.
 */
class MiniAppActionExecutorTest {

    @TempDir
    lateinit var tempDir: Path

    private lateinit var installRoot: File
    private lateinit var dataStore: MiniAppDataStore
    private lateinit var controller: MiniAppScreenController

    private val miniAppId = "com.example.actions"

    @BeforeEach
    fun setup() {
        installRoot = File(tempDir.toFile(), "installed")
        dataStore = MiniAppDataStore(installRoot)
        controller = MiniAppScreenController(MiniAppInterpreter(installRoot), dataStore)
    }

    private fun executor(
        calls: MutableList<Pair<String, Map<String, Any?>>> = mutableListOf(),
        outcome: (String) -> ActionResult = { ActionResult.Success(mapOf("text" to "dictado")) },
    ) = MiniAppActionExecutor(controller) { name, params ->
        calls += name to params
        outcome(name)
    }

    // ─── Resolución de params (pura) ────────────────────────────────────────

    @Test
    fun `params resolve literals, fields and previous results`() {
        val fields = mapOf("title" to "Hola", "count" to "3")
        val result = ActionResult.Success(mapOf("text" to "dictado", "n" to 7))

        assertEquals("literal", MiniAppActionParams.resolve("literal", fields, null))
        assertEquals("Hola", MiniAppActionParams.resolve("=title", fields, null))
        assertEquals("", MiniAppActionParams.resolve("=missing", fields, null))
        assertEquals("dictado", MiniAppActionParams.resolve("\${result.text}", fields, result))
        assertEquals("7", MiniAppActionParams.resolve("\${result.n}", fields, result))
        assertEquals("", MiniAppActionParams.resolve("\${result.nope}", fields, result))
        assertEquals("Dijo: dictado", MiniAppActionParams.resolve("Dijo: \${result.text}", fields, result))
        assertEquals("", MiniAppActionParams.resolve("\${result.text}", fields, null))
    }

    // ─── Encadenado ─────────────────────────────────────────────────────────

    @Test
    fun `params resolve event data alongside results`() {
        val fields = mapOf("title" to "Hola")
        val result = ActionResult.Success(mapOf("text" to "dictado"))
        val event = mapOf("accelerometerX" to "0.42", "text" to "hablado")

        assertEquals("0.42", MiniAppActionParams.resolve("\${event.accelerometerX}", fields, result, event))
        assertEquals("", MiniAppActionParams.resolve("\${event.missing}", fields, result, event))
        assertEquals("", MiniAppActionParams.resolve("\${event.text}", fields, result, null))
        assertEquals(
            "dictado + hablado",
            MiniAppActionParams.resolve("\${result.text} + \${event.text}", fields, result, event),
        )
    }

    @Test
    fun `runEvent executes onEvent with event data`() = runBlocking {
        val calls = mutableListOf<Pair<String, Map<String, Any?>>>()
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM, fields = listOf(MiniAppField.Field("lectura")))
        val onEvent = listOf(
            MiniAppAction(type = MiniAppActionType.SET, field = "lectura", value = "\${event.accelerometerX}"),
            MiniAppAction(
                type = MiniAppActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "Eje: \${event.accelerometerX}"),
                onSuccess = listOf(
                    MiniAppAction(type = MiniAppActionType.SET, field = "lectura", value = "\${result.text}")
                ),
            ),
        )

        val effects = executor(calls).runEvent(
            onEvent,
            MiniAppActionExecutor.Environment(miniAppId, screen),
            mapOf("accelerometerX" to "0.42"),
        )

        assertEquals(listOf("tts.speak"), calls.map { it.first })
        assertEquals("Eje: 0.42", calls.first().second["text"])
        val sets = effects.filterIsInstance<MiniAppEffect.SetField>()
        assertEquals("0.42", sets.firstOrNull { it.field == "lectura" }?.value)
        assertTrue(sets.any { it.value == "dictado" }, "nested call result stays available: $effects")
    }

    @Test
    fun `call success chains into set with the previous result`() = runBlocking {
        val calls = mutableListOf<Pair<String, Map<String, Any?>>>()
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM, fields = listOf(MiniAppField.Field("title")))
        val action = MiniAppAction(
            type = MiniAppActionType.CALL,
            plugin = "speech",
            action = "listen",
            params = mapOf("language" to "es", "hint" to "=title"),
            onSuccess = listOf(
                MiniAppAction(type = MiniAppActionType.SET, field = "title", value = "\${result.text}")
            ),
        )

        val effects = executor(calls).run(
            action,
            MiniAppActionExecutor.Environment(miniAppId, screen, fields = mapOf("title" to "previo")),
        )

        assertEquals(listOf("speech.listen"), calls.map { it.first })
        assertEquals("es", calls.first().second["language"])
        assertEquals("previo", calls.first().second["hint"], "params resolve =field")
        assertTrue(effects.any { it is MiniAppEffect.SetField && it.field == "title" && it.value == "dictado" })
    }

    @Test
    fun `call error runs onError chain when present`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM, fields = listOf(MiniAppField.Field("status")))
        val action = MiniAppAction(
            type = MiniAppActionType.CALL,
            plugin = "openai",
            action = "converse",
            params = mapOf("message" to "hola"),
            onError = listOf(
                MiniAppAction(type = MiniAppActionType.SET, field = "status", value = "sin conexión")
            ),
        )

        val effects = executor(outcome = { ActionResult.Error("boom") }).run(
            action,
            MiniAppActionExecutor.Environment(miniAppId, screen),
        )

        assertTrue(effects.any { it is MiniAppEffect.SetField && it.value == "sin conexión" })
        assertTrue(effects.none { it is MiniAppEffect.Snackbar }, "onError handled it, no default snackbar")
    }

    @Test
    fun `call error without onError becomes a snackbar with the plugin message`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM)
        val action = MiniAppAction(
            type = MiniAppActionType.CALL,
            plugin = "openai",
            action = "converse",
        )

        val effects = executor(outcome = { ActionResult.Error("La key no está configurada") }).run(
            action,
            MiniAppActionExecutor.Environment(miniAppId, screen),
        )

        assertEquals(
            listOf("La key no está configurada"),
            effects.filterIsInstance<MiniAppEffect.Snackbar>().map { it.message },
        )
    }

    @Test
    fun `call error with explicit empty onError is swallowed silently`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM)
        val action = MiniAppAction(
            type = MiniAppActionType.CALL,
            plugin = "http",
            action = "get",
            onError = emptyList(),
        )

        val effects = executor(outcome = { ActionResult.Error("timeout") }).run(
            action,
            MiniAppActionExecutor.Environment(miniAppId, screen),
        )

        assertTrue(effects.isEmpty(), "explicit empty onError must produce no effects — got: $effects")
    }

    @Test
    fun `if runs the then branch when the condition holds`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM, fields = listOf(MiniAppField.Field("status")))
        val action = MiniAppAction(
            type = MiniAppActionType.IF,
            left = "10",
            op = "gt",
            right = "5",
            thenActions = listOf(MiniAppAction(type = MiniAppActionType.SET, field = "status", value = "alto")),
            elseActions = listOf(MiniAppAction(type = MiniAppActionType.SET, field = "status", value = "bajo")),
        )

        val effects = executor().run(action, MiniAppActionExecutor.Environment(miniAppId, screen))

        assertTrue(effects.any { it is MiniAppEffect.SetField && it.value == "alto" }, "got: $effects")
        assertTrue(effects.none { it is MiniAppEffect.SetField && it.value == "bajo" })
    }

    @Test
    fun `if runs the else branch when the condition fails`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM, fields = listOf(MiniAppField.Field("status")))
        val action = MiniAppAction(
            type = MiniAppActionType.IF,
            left = "2",
            op = "gt",
            right = "5",
            thenActions = listOf(MiniAppAction(type = MiniAppActionType.SET, field = "status", value = "alto")),
            elseActions = listOf(MiniAppAction(type = MiniAppActionType.SET, field = "status", value = "bajo")),
        )

        val effects = executor().run(action, MiniAppActionExecutor.Environment(miniAppId, screen))

        assertTrue(effects.any { it is MiniAppEffect.SetField && it.value == "bajo" }, "got: $effects")
    }

    @Test
    fun `if with an unknown operator reports a snackbar`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM)
        val action = MiniAppAction(type = MiniAppActionType.IF, left = "1", op = "bogus", right = "2")

        val effects = executor().run(action, MiniAppActionExecutor.Environment(miniAppId, screen))

        assertTrue(effects.any { it is MiniAppEffect.Snackbar }, "got: $effects")
    }

    @Test
    fun `showDialog produces a Dialog effect and requires a message`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM)
        val ok = MiniAppAction(type = MiniAppActionType.SHOW_DIALOG, title = "Aviso", message = "Hola")
        val effects = executor().run(ok, MiniAppActionExecutor.Environment(miniAppId, screen))
        val dialog = effects.filterIsInstance<MiniAppEffect.Dialog>().singleOrNull()
        assertEquals("Aviso", dialog?.title)
        assertEquals("Hola", dialog?.message)

        val missing = MiniAppAction(type = MiniAppActionType.SHOW_DIALOG)
        val missingEffects = executor().run(missing, MiniAppActionExecutor.Environment(miniAppId, screen))
        assertTrue(missingEffects.any { it is MiniAppEffect.Snackbar }, "got: $missingEffects")
    }

    @Test
    fun `set on a detail record persists through the controller`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.DETAIL, entity = "notes", fields = listOf(MiniAppField.Field("title")))
        val saved = dataStore.save(
            miniAppId,
            "notes",
            buildJsonObject { put("title", JsonPrimitive("original")) },
        )
        val recordId = saved["id"]!!.jsonPrimitive.content

        val action = MiniAppAction(
            type = MiniAppActionType.CALL,
            plugin = "speech",
            action = "listen",
            onSuccess = listOf(
                MiniAppAction(type = MiniAppActionType.SET, field = "title", value = "\${result.text}")
            ),
        )

        val effects = executor().run(
            action,
            MiniAppActionExecutor.Environment(
                miniAppId, screen, recordId = recordId, fields = saved.textFields(),
            ),
        )

        assertTrue(effects.any { it is MiniAppEffect.RecordUpdated && it.field == "title" })
        assertEquals(
            "dictado",
            dataStore.get(miniAppId, "notes", recordId)!!["title"]!!.jsonPrimitive.content,
        )
    }

    // ─── Navegación y errores de forma ──────────────────────────────────────

    @Test
    fun `navigate resolves relative routes to the mini app`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.LIST)
        val relative = MiniAppAction(type = MiniAppActionType.NAVIGATE, route = "form")
        val absolute = MiniAppAction(type = MiniAppActionType.NAVIGATE, route = "home/list")

        val relativeEffects = executor().run(relative, MiniAppActionExecutor.Environment(miniAppId, screen))
        val absoluteEffects = executor().run(absolute, MiniAppActionExecutor.Environment(miniAppId, screen))

        assertEquals(listOf("$miniAppId/form"), relativeEffects.filterIsInstance<MiniAppEffect.Navigate>().map { it.route })
        assertEquals(listOf("home/list"), absoluteEffects.filterIsInstance<MiniAppEffect.Navigate>().map { it.route })
    }

    @Test
    fun `malformed actions report honest snackbars`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM)
        val environment = MiniAppActionExecutor.Environment(miniAppId, screen)

        val cases = listOf(
            MiniAppAction(type = MiniAppActionType.CALL, plugin = "tts"),
            MiniAppAction(type = MiniAppActionType.SET),
            MiniAppAction(type = MiniAppActionType.NAVIGATE),
            MiniAppAction(type = MiniAppActionType.OPEN_URL),
            MiniAppAction(type = MiniAppActionType.SHARE),
        )

        cases.forEach { action ->
            val effects = executor().run(action, environment)
            assertEquals(1, effects.size, "expected a single snackbar for $action")
            assertTrue(effects.first() is MiniAppEffect.Snackbar, "got: $effects")
        }
    }

    @Test
    fun `chains deeper than the limit are cut with a message`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM)

        fun nested(level: Int): MiniAppAction = MiniAppAction(
            type = MiniAppActionType.CALL,
            plugin = "tts",
            action = "speak",
            onSuccess = if (level < 8) listOf(nested(level + 1)) else emptyList(),
        )

        val effects = executor().run(
            nested(1),
            MiniAppActionExecutor.Environment(miniAppId, screen),
        )

        assertTrue(
            effects.any { it is MiniAppEffect.Snackbar && it.message.contains("profunda") },
            "got: $effects",
        )
    }

    @Test
    fun `requestPermission inside a chain is answered honestly`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM, fields = listOf(MiniAppField.Field("title")))

        val effects = executor().run(
            MiniAppAction(type = MiniAppActionType.REQUEST_PERMISSION, permission = "camera"),
            MiniAppActionExecutor.Environment(miniAppId, screen),
        )

        assertTrue(
            effects.any { it is MiniAppEffect.Snackbar && it.message.contains("como botón") },
            "got: $effects",
        )
    }

    @Test
    fun `showChoose inside a chain is answered honestly`() = runBlocking {
        val screen = MiniAppScreen(type = MiniAppScreenType.FORM, fields = listOf(MiniAppField.Field("title")))

        val effects = executor().run(
            MiniAppAction(
                type = MiniAppActionType.SHOW_CHOOSE,
                message = "¿Seguro?",
                options = listOf("Sí", "No"),
            ),
            MiniAppActionExecutor.Environment(miniAppId, screen),
        )

        assertTrue(
            effects.any { it is MiniAppEffect.Snackbar && it.message.contains("como botón") },
            "got: $effects",
        )
    }
}
