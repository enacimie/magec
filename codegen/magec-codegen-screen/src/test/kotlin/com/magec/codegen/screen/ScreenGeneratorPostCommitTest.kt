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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Cadenas `call` en `onSave`/`onDelete` (T11): se ejecutan tras el commit y
 * antes del back; los resultados anidan con `${result.x}` como en botones.
 */
class ScreenGeneratorPostCommitTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        plugins = listOf(PluginRef(id = "tts", version = "1.0.0")),
        entities = mapOf(
            "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `onSave call chain runs before navigation back`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    onSave = listOf(
                        Action(type = ActionType.SAVE, validate = true),
                        Action(
                            type = ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                        ),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")

        val effectAt = screen.indexOf("LaunchedEffect(state.saveSuccess)")
        val dispatchAt = screen.indexOf("dispatchAction(\"tts.speak\"", effectAt)
        val backAt = screen.indexOf("onNavigate(\"back\")", effectAt)
        assertTrue(effectAt >= 0, "saveSuccess effect missing — got:\n$screen")
        assertTrue(dispatchAt in effectAt until backAt, "call must run BEFORE back — got:\n$screen")
        assertTrue(
            screen.contains("postSaveResult0") || screen.contains("postCommitResult0"),
            "chain result variable missing — got:\n$screen",
        )
    }

    @Test
    fun `onDelete uses its own flag and runs its chain before back`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    onDelete = listOf(
                        Action(type = ActionType.DELETE),
                        Action(
                            type = ActionType.CALL,
                            plugin = "tts",
                            action = "stop",
                        ),
                    ),
                ),
                "TaskWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Task",
                    fields = emptyList(),
                    steps = mapOf("S" to listOf("title")),
                    onDelete = listOf(
                        Action(type = ActionType.DELETE),
                        Action(
                            type = ActionType.CALL,
                            plugin = "tts",
                            action = "stop",
                        ),
                    ),
                ),
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val form = screenFile("TaskFormScreen.kt")
        val wizard = screenFile("TaskWizardScreen.kt")

        // El delete ya no reutiliza saveSuccess: bandera propia + cadena antes del back.
        assertTrue(form.contains("LaunchedEffect(state.deleted)"), "form deleted effect missing — got:\n$form")
        val delEffect = form.indexOf("LaunchedEffect(state.deleted)")
        val stopAt = form.indexOf("dispatchAction(\"tts.stop\"", delEffect)
        val backAt = form.indexOf("onNavigate(\"back\")", delEffect)
        assertTrue(stopAt in delEffect until backAt, "onDelete chain must run before back — got:\n$form")
        assertTrue(form.contains("deleted = true") || screenFile("TaskFormViewModel.kt").contains("deleted = true"),
            "VM delete must set deleted flag — got:\n$form")

        assertTrue(wizard.contains("LaunchedEffect(state.deleted)"), "wizard deleted effect missing — got:\n$wizard")
        val wDel = wizard.indexOf("LaunchedEffect(state.deleted)")
        val wStop = wizard.indexOf("dispatchAction(\"tts.stop\"", wDel)
        assertTrue(wStop in wDel until wizard.indexOf("onNavigate(\"back\")", wDel), "wizard chain must run before back")
    }
}
