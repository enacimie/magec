package com.magec.codegen.screen

import com.magec.dsl.model.Action
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.EventSubscription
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
 * Wizard con runtime de acciones (B2 + B8): pasos condicionales de verdad
 * (el paso 0 ya no queda siempre compuesto), botones `call`/
 * `requestPermission` y suscripciones `events:`.
 */
class ScreenGeneratorWizardTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        use = listOf("camera"),
        plugins = listOf(
            PluginRef(id = "tts", version = "1.0.0"),
            PluginRef(id = "sensors", version = "1.0.0"),
        ),
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "response" to Field(type = FieldType.TEXT, optional = true),
                    "notes" to Field(type = FieldType.TEXT, optional = true),
                    "status" to Field(type = FieldType.ENUM, optional = true, values = listOf("A", "B")),
                )
            )
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `every step is guarded by currentStep including step zero`() {
        val spec = spec(
            mapOf(
                "TaskWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Task",
                    steps = linkedMapOf(
                        "Paso 1" to listOf("title"),
                        "Paso 2" to listOf("response"),
                        "Paso 3" to listOf("notes"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskWizardScreen.kt")

        assertTrue(screen.contains("if (currentStep == 0) {"), "step 0 must be conditional — got:\n$screen")
        assertTrue(screen.contains("if (currentStep == 1) {"), "step 1 must be conditional — got:\n$screen")
        assertTrue(screen.contains("if (currentStep == 2) {"), "step 2 must be conditional — got:\n$screen")
    }

    @Test
    fun `wizard emits call buttons with setFromResult`() {
        val spec = spec(
            mapOf(
                "TaskWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Task",
                    steps = linkedMapOf("Paso 1" to listOf("title")),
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
        val screen = screenFile("TaskWizardScreen.kt")
        val viewModel = screenFile("TaskWizardViewModel.kt")

        assertTrue(screen.contains("actionScope.launch"), "actionScope missing — got:\n$screen")
        assertTrue(screen.contains("dispatchAction(\"tts.speak\""), "dispatch missing — got:\n$screen")
        assertTrue(
            screen.contains("\"text\" to (state.form?.entity?.title)"),
            "param must read form state — got:\n$screen",
        )
        assertTrue(
            screen.contains("viewModel.setFromResult(\"response\""),
            "chain must use setFromResult — got:\n$screen",
        )
        assertTrue(
            viewModel.contains("fun setFromResult(`field`: String, `value`: Any?)"),
            "setFromResult must exist in the ViewModel — got:\n$viewModel",
        )
        assertTrue(screen.contains("snackbarHost = { SnackbarHost(snackbarHostState) }"), "snackbar host missing")
    }

    @Test
    fun `wizard collects events and writes through setFromResult`() {
        val spec = spec(
            mapOf(
                "TaskWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Task",
                    steps = linkedMapOf("Paso 1" to listOf("title")),
                    events = listOf(
                        EventSubscription(
                            plugin = "sensors",
                            event = "motion",
                            throttleMs = "2000",
                            onEvent = listOf(
                                Action(
                                    type = ActionType.SET,
                                    field = "response",
                                    value = "\${event.light}",
                                )
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskWizardScreen.kt")
        val viewModel = screenFile("TaskWizardViewModel.kt")

        assertTrue(screen.contains("getEvent(\"sensors.motion\")"), "event flow missing — got:\n$screen")
        assertTrue(screen.contains(".sample(2000L)"), "throttle missing — got:\n$screen")
        assertTrue(
            screen.contains("viewModel.setFromResult(\"response\""),
            "event set must call setFromResult — got:\n$screen",
        )
        assertTrue(
            viewModel.contains("fun setFromResult(`field`: String, `value`: Any?)"),
            "setFromResult must exist for events — got:\n$viewModel",
        )
    }

    @Test
    fun `wizard emits permission buttons`() {
        val spec = spec(
            mapOf(
                "TaskWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Task",
                    steps = linkedMapOf("Paso 1" to listOf("title")),
                    actions = listOf(
                        Action(
                            type = ActionType.REQUEST_PERMISSION,
                            label = "Permitir cámara",
                            permission = "camera",
                            onSuccess = listOf(
                                Action(type = ActionType.SET, field = "response", value = "concedido")
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskWizardScreen.kt")

        assertTrue(
            screen.contains("ActivityResultContracts.RequestPermission()"),
            "permission launcher missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("viewModel.setFromResult(\"response\", \"concedido\")"),
            "granted branch must write the field — got:\n$screen",
        )
    }

    @Test
    fun `enum expanded state is declared outside the conditional steps`() {
        val spec = spec(
            mapOf(
                "TaskWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Task",
                    steps = linkedMapOf(
                        "Paso 1" to listOf("title"),
                        "Paso 2" to listOf("status"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskWizardScreen.kt")

        val expandedAt = screen.indexOf("var statusExpanded by remember")
        val scaffoldAt = screen.indexOf("Scaffold(")
        assertTrue(expandedAt >= 0, "expanded state missing — got:\n$screen")
        assertTrue(
            expandedAt < scaffoldAt,
            "expanded state must live in the unconditional part (before Scaffold) — got:\n$screen",
        )
        // Y no se declara dentro del paso (evita el cambio de slot de remember).
        assertTrue(
            screen.split("var statusExpanded by remember").size - 1 == 1,
            "expanded state must be declared exactly once — got:\n$screen",
        )
    }
}
