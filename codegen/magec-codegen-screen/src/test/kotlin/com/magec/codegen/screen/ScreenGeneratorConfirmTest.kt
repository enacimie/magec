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
 * `confirm` (T15): stops being decorative - the wired buttons (delete of the
 * detail, call del form) emiten un AlertDialog real cuyo ACEPTAR ejecuta la
 * acción; el botón abre el diálogo en lugar de actuar directo.
 */
class ScreenGeneratorConfirmTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        plugins = listOf(PluginRef(id = "tts", version = "1.0.0")),
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)),
            )
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `detail delete with confirm opens a dialog and only deletes on accept`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        Action(type = ActionType.DELETE, label = "Borrar", confirm = "¿Seguro que quieres borrar?"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        // Dialog state.
        assertTrue(
            screen.contains("var detailConfirm0 by remember { mutableStateOf(false) }"),
            "confirm state missing — got:\n$screen",
        )
        // The button no longer deletes directly: it opens the dialog.
        assertTrue(
            screen.contains("onClick = { detailConfirm0 = true }"),
            "delete button must open the dialog — got:\n$screen",
        )
        // El diálogo ejecuta delete solo en Aceptar, con el mensaje del YAML.
        assertTrue(
            screen.contains("if (detailConfirm0) {"),
            "dialog block missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("detailConfirm0 = false; viewModel.delete()"),
            "accept must run delete — got:\n$screen",
        )
        assertTrue(
            screen.contains("R.string.screen_task_detail_action_borrar_confirm"),
            "message must come from the generated confirm resource — got:\n$screen",
        )
    }

    @Test
    fun `call button with confirm routes the chain through the dialog`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    actions = listOf(
                        Action(
                            type = ActionType.CALL,
                            label = "Hablar",
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                            confirm = "¿Pronunciar?",
                        ),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")

        // El cuerpo vive en un lambda capturado una sola vez, lo invoca Aceptar.
        assertTrue(
            screen.contains("val formConfirm0Body: () -> Unit = {"),
            "call body must be captured in a lambda — got:\n$screen",
        )
        assertTrue(
            screen.contains("formConfirm0 = false; formConfirm0Body()"),
            "accept must run the captured body — got:\n$screen",
        )
        assertTrue(
            screen.contains("onClick = { formConfirm0 = true },"),
            "call button must open the dialog — got:\n$screen",
        )
        assertTrue(
            screen.contains("dispatchAction(\"tts.speak\""),
            "the chain must still dispatch inside the lambda — got:\n$screen",
        )
    }
}
