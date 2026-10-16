package com.magec.codegen.screen

import com.magec.dsl.model.Action
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.PluginRef
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.Setting
import com.magec.dsl.model.SettingType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Acciones `type: call` (F2): despacho al PluginRegistry con params,
 * binding de resultado (`${result.x}`) y cadenas onSuccess/onError.
 */
class ScreenGeneratorCallActionTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>, secrets: List<String> = emptyList()) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        plugins = listOf(PluginRef(id = "tts", version = "1.0.0")),
        secrets = secrets,
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "count" to Field(type = FieldType.INT, optional = true),
                    "response" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `detail call emits dispatch with params, snackbar and chain`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            label = "Leer",
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                            onSuccess = listOf(
                                Action(
                                    type = ActionType.SET,
                                    field = "response",
                                    value = "\${result.text}",
                                )
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")
        val viewModel = screenFile("TaskDetailViewModel.kt")

        assertTrue(screen.contains("actionScope.launch"), "call must run in a coroutine scope — got:\n$screen")
        assertTrue(screen.contains("dispatchAction(\"tts.speak\""), "must dispatch tts.speak")
        assertTrue(screen.contains("\"text\" to (item.data.title)"), "param must transpile =title to item.data.title")
        assertTrue(screen.contains("snackbarHostState.showSnackbar"), "errors must surface via snackbar")
        assertTrue(screen.contains("viewModel.setField(\"response\""), "onSuccess set must call setField")
        assertTrue(screen.contains("pluginResult0.data[\"text\"]"), "result template must read pluginResult0 data")
        assertTrue(screen.contains("snackbarHost = { SnackbarHost(snackbarHostState) }"), "snackbar host required")
        assertTrue(viewModel.contains("fun setField(`field`: String, `value`: Any?)"), "setField must accept plugin results — got:\n$viewModel")
        assertTrue(
            viewModel.contains("\"count\" -> item.copy(count = text.toIntOrNull())"),
            "typed conversion for numeric fields — got:\n$viewModel"
        )
    }

    @Test
    fun `detail call without onError still reports via snackbar`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            label = "Guardar",
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "Hola"),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("is com.magec.runtime.plugin.ActionResult.Error -> {"))
        assertTrue(screen.contains("snackbarHostState.showSnackbar(pluginResult0.message)"))
    }

    @Test
    fun `detail call with explicit empty onError swallows errors silently`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            label = "Sondear",
                            plugin = "http",
                            action = "get",
                            params = mapOf("url" to "https://example.com/status"),
                            onError = emptyList(),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("is com.magec.runtime.plugin.ActionResult.Error -> {"))
        assertFalse(
            screen.contains("snackbarHostState.showSnackbar(pluginResult0.message)"),
            "explicit empty onError must not emit the default snackbar — got:\n$screen",
        )
    }

    @Test
    fun `form call reads fields from form state and chains into setFromResult`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            label = "Pronunciar",
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                            onSuccess = listOf(
                                Action(
                                    type = ActionType.SET,
                                    field = "response",
                                    value = "\${result.text}",
                                )
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")
        val viewModel = screenFile("TaskFormViewModel.kt")

        assertTrue(screen.contains("actionScope.launch"), "actionScope missing — got:\n$screen")
        assertTrue(screen.contains("dispatchAction(\"tts.speak\""), "dispatch missing — got:\n$screen")
        assertTrue(
            screen.contains("\"text\" to (state.form?.entity?.title)"),
            "form param must read from state.form?.entity — got:\n$screen"
        )
        assertTrue(screen.contains("viewModel.setFromResult(\"response\""), "chain must use setFromResult")
        assertTrue(viewModel.contains("fun setFromResult(`field`: String, `value`: Any?)"), "setFromResult missing — got:\n$viewModel")
        assertTrue(viewModel.contains("\"response\" -> form.entity.copy(response = text.ifBlank { null })"), "response copy missing — got:\n$viewModel")
    }

    @Test
    fun `literal params are emitted verbatim`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "Hola \"mundo\"", "rate" to "1.2"),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("dispatchAction(\"tts.speak\""))
        assertTrue(screen.contains("\"Hola \\\"mundo\\\"\""), "quotes must be escaped — got:\n$screen")
        assertTrue(screen.contains("\"rate\" to \"1.2\""))
    }

    @Test
    fun `a lone equals sign is a literal, not SEL`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            plugin = "text",
                            action = "after",
                            params = mapOf("text" to "=title", "delimiter" to "="),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("\"delimiter\" to \"=\""), "lone '=' must stay literal — got:\n$screen")
        assertTrue(screen.contains("\"text\" to (item.data.title)"), "real SEL still transpiles — got:\n$screen")
    }

    @Test
    fun `chained if emits ConditionEval with then and else branches`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            plugin = "http",
                            action = "get",
                            params = mapOf("url" to "https://example.com/n"),
                            onSuccess = listOf(
                                Action(
                                    type = ActionType.IF,
                                    left = "\${result.value}",
                                    op = "gt",
                                    right = "5",
                                    thenActions = listOf(
                                        Action(type = ActionType.SET, field = "response", value = "alto")
                                    ),
                                    elseActions = listOf(
                                        Action(type = ActionType.SHOW_SNACKBAR, message = "bajo")
                                    ),
                                )
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(
            screen.contains("if (com.magec.runtime.data.ConditionEval.compare("),
            "if must compare via ConditionEval — got:\n$screen",
        )
        assertTrue(screen.contains("\"gt\""), "operator literal missing — got:\n$screen")
        assertTrue(screen.contains("pluginResult0.data[\"value\"]"), "left must read the result — got:\n$screen")
        assertTrue(screen.contains("viewModel.setField(\"response\""), "then branch missing — got:\n$screen")
        assertTrue(screen.contains("snackbarHostState.showSnackbar((\"bajo\")"), "else branch missing — got:\n$screen")
    }

    @Test
    fun `detail navigate with params builds an encoded query string`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.NAVIGATE,
                            label = "Jugar",
                            route = "Navegador",
                            params = mapOf("url" to "=title"),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(
            screen.contains("onNavigate(\"Navegador?\" + \"url=\" + android.net.Uri.encode(((item.data.title))?.toString() ?: \"\"))"),
            "navigate params must build an encoded query — got:\n$screen",
        )
    }

    @Test
    fun `navigate resultField emits a PluginResults observer`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.NAVIGATE,
                            label = "Foto",
                            route = "Foto",
                            resultField = "response",
                        )
                    ),
                ),
                "Foto" to Screen(type = ScreenType.PLUGIN, plugin = "camera", screen = "capture"),
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(
            screen.contains("com.magec.runtime.plugin.PluginResults.flow.collect"),
            "result observer missing — got:\n$screen",
        )
        assertTrue(screen.contains("results[\"camera/capture\"]"), "observer must key on the plugin route")
        assertTrue(screen.contains("viewModel.setField(\"response\", value)"), "observer must store into the field")
        assertTrue(
            screen.contains("com.magec.runtime.plugin.PluginResults.clear(\"camera/capture\")"),
            "observer must consume the value",
        )
    }

    @Test
    fun `showChoose emits a two-button dialog with its branches`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.SHOW_CHOOSE,
                            label = "Elegir",
                            title = "Confirmar",
                            message = "¿Seguro?",
                            options = listOf("Sí", "No"),
                            thenActions = listOf(Action(type = ActionType.SET, field = "response", value = "si")),
                            elseActions = listOf(Action(type = ActionType.SHOW_SNACKBAR, message = "no")),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("var showChoose0 by remember"), "choose state missing — got:\n$screen")
        assertTrue(screen.contains("androidx.compose.material3.AlertDialog("), "dialog missing")
        assertTrue(screen.contains("confirmButton = {"), "confirm button missing")
        assertTrue(screen.contains("dismissButton = {"), "dismiss button missing")
        assertTrue(screen.contains("viewModel.setField(\"response\", \"si\")"), "then branch missing — got:\n$screen")
        assertTrue(screen.contains("snackbarHostState.showSnackbar((\"no\")"), "else branch missing — got:\n$screen")
    }

    @Test
    fun `showChoose with cancelable false ignores outside dismissal`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.SHOW_CHOOSE,
                            label = "Elegir",
                            message = "¿Seguro?",
                            options = listOf("Sí", "No"),
                            cancelable = false,
                            thenActions = listOf(Action(type = ActionType.BACK)),
                            elseActions = listOf(Action(type = ActionType.BACK)),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(
            screen.contains("onDismissRequest = { /* not cancelable */ }"),
            "cancelable:false must not dismiss — got:\n$screen",
        )
    }

    @Test
    fun `showDialog emits an AlertDialog host and a button that opens it`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.SHOW_DIALOG,
                            label = "Ayuda",
                            title = "Aviso",
                            message = "Pulsa Guardar para terminar",
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("androidx.compose.material3.AlertDialog("), "dialog host missing — got:\n$screen")
        assertTrue(screen.contains("var dialogMessage by remember"), "dialog state missing — got:\n$screen")
        assertTrue(screen.contains("dialogMessage = (\"Pulsa Guardar para terminar\")"), "open action missing — got:\n$screen")
        assertTrue(screen.contains("dialogTitle = (\"Aviso\")"), "title missing — got:\n$screen")
    }

    @Test
    fun `secret references in params become generated constants`() {
        val spec = spec(
            screens = mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "secret.MY_KEY"),
                        )
                    ),
                )
            ),
            secrets = listOf("MY_KEY"),
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(
            screen.contains("com.example.app.generated.Secrets.MY_KEY"),
            "secret param must reference the generated constant — got:\n$screen"
        )
        assertFalse(screen.contains("\"MY_KEY\""), "secret name must not leak as a literal value")
    }

    @Test
    fun `nested call chains get their own result scope`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                            onSuccess = listOf(
                                Action(
                                    type = ActionType.CALL,
                                    plugin = "tts",
                                    action = "stop",
                                    onSuccess = listOf(
                                        Action(
                                            type = ActionType.SET,
                                            field = "response",
                                            value = "\${result.text}",
                                        )
                                    ),
                                )
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("pluginResult0"), "outer call needs its own result — got:\n$screen")
        assertTrue(screen.contains("pluginResult1"), "nested call needs a distinct result — got:\n$screen")
        assertTrue(
            screen.contains("pluginResult1.data[\"text\"]"),
            "templates inside the nested chain must bind to the inner result — got:\n$screen"
        )
        assertFalse(screen.contains("pluginResult2"), "no scope beyond the declared nesting")
    }

    @Test
    fun `feature-less screens do not gain snackbar machinery`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(type = ActionType.BACK, label = "Volver"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertFalse(screen.contains("snackbarHostState"), "no snackbar without call actions")
        assertFalse(screen.contains("actionScope"), "no coroutine scope without call actions")
    }

    @Test
    fun `sibling calls in the same onSuccess declare unique result vars`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "Hola"),
                            onSuccess = listOf(
                                Action(
                                    type = ActionType.CALL,
                                    plugin = "sound",
                                    action = "tone",
                                    params = mapOf("note" to "A4"),
                                ),
                                Action(
                                    type = ActionType.CALL,
                                    plugin = "sound",
                                    action = "vibrate",
                                ),
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        // Dos call hermanos no pueden redeclarar la misma val en el mismo bloque.
        assertEquals(
            1,
            Regex("val pluginResult1 =").findAll(screen).count(),
            "pluginResult1 must be declared exactly once — got:\n$screen",
        )
        assertTrue(
            screen.contains("val pluginResult2 ="),
            "the second sibling must get its own var — got:\n$screen",
        )
        assertTrue(
            screen.contains("snackbarHostState.showSnackbar(pluginResult1.message)"),
            "first sibling error path missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("snackbarHostState.showSnackbar(pluginResult2.message)"),
            "second sibling error path missing — got:\n$screen",
        )
    }

    @Test
    fun `sibling calls in the same onEvent declare unique result vars`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    events = listOf(
                        com.magec.dsl.model.EventSubscription(
                            plugin = "tts",
                            event = "done",
                            onEvent = listOf(
                                Action(
                                    type = ActionType.CALL,
                                    plugin = "sound",
                                    action = "tone",
                                    params = mapOf("note" to "A4"),
                                ),
                                Action(
                                    type = ActionType.CALL,
                                    plugin = "sound",
                                    action = "vibrate",
                                ),
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertEquals(
            1,
            Regex("val event0Result0 =").findAll(screen).count(),
            "event0Result0 must be declared exactly once — got:\n$screen",
        )
        assertTrue(
            screen.contains("val event0Result1 ="),
            "second onEvent call must get its own var — got:\n$screen",
        )
    }

    @Test
    fun `detail call with settings param emits snapshot and reads live value`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            label = "Leer",
                            plugin = "tts",
                            action = "speak",
                            params = mapOf(
                                "text" to "=title",
                                "language" to "=settings.voice",
                            ),
                        )
                    ),
                )
            )
        ).copy(
            settings = mapOf(
                "voice" to Setting(type = SettingType.TEXT, default = "es-ES"),
                "loud" to Setting(type = SettingType.BOOLEAN, default = "true"),
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(
            screen.contains(
                "val setting_voice by org.koin.java.KoinJavaComponent.getKoin()" +
                    ".get<com.magec.runtime.data.SettingsDataStore>()" +
                    ".getString(\"voice\", \"es-ES\").collectAsStateWithLifecycle(initialValue = \"es-ES\")"
            ),
            "must emit a reactive snapshot for the referenced setting — got:\n$screen",
        )
        assertTrue(
            screen.contains("\"language\" to (setting_voice)"),
            "param must read the snapshot — got:\n$screen",
        )
        assertFalse(
            screen.contains("setting_loud"),
            "unreferenced settings must not emit code — got:\n$screen",
        )
    }

    @Test
    fun `detail call without settings refs emits no snapshot`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            label = "Leer",
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                        )
                    ),
                )
            )
        ).copy(
            settings = mapOf("voice" to Setting(type = SettingType.TEXT, default = "es-ES"))
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertFalse(screen.contains("setting_"), "no snapshot without settings refs — got:\n$screen")
        assertFalse(screen.contains("SettingsDataStore"), "no DataStore read without settings refs")
    }
}
