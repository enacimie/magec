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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Suscripciones `events:` (F3): colección del flujo del plugin con
 * `${event.x}`, muestreo y cadenas con ámbito propio.
 */
class ScreenGeneratorEventTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        plugins = listOf(
            PluginRef(id = "sensors", version = "1.0.0"),
            PluginRef(id = "tts", version = "1.0.0"),
        ),
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "response" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `detail motion subscription samples and binds event data`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    events = listOf(
                        EventSubscription(
                            plugin = "sensors",
                            event = "motion",
                            throttleMs = "2000",
                            onEvent = listOf(
                                Action(
                                    type = ActionType.SET,
                                    field = "response",
                                    value = "\${event.accelerometerX}",
                                )
                            ),
                        ),
                        EventSubscription(
                            plugin = "tts",
                            event = "done",
                            onEvent = listOf(
                                Action(
                                    type = ActionType.CALL,
                                    plugin = "tts",
                                    action = "speak",
                                    params = mapOf("text" to "Oído: \${event.text}"),
                                    onSuccess = listOf(
                                        Action(
                                            type = ActionType.SET,
                                            field = "response",
                                            value = "\${result.text}",
                                        )
                                    ),
                                )
                            ),
                        ),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("getEvent(\"sensors.motion\")"), "must collect the motion flow — got:\n$screen")
        assertTrue(screen.contains(".sample(2000L)"), "throttle must sample the flow — got:\n$screen")
        assertTrue(screen.contains("collect { event0 ->"), "first subscription gets event0 — got:\n$screen")
        assertTrue(
            screen.contains("event0[\"accelerometerX\"]"),
            "event template must read event0 data — got:\n$screen"
        )
        assertTrue(screen.contains("getEvent(\"tts.done\")"), "second subscription collected — got:\n$screen")
        assertTrue(screen.contains("collect { event1 ->"), "second subscription gets event1 — got:\n$screen")
        assertTrue(
            screen.contains("event1[\"text\"]"),
            "nested chain keeps the event scope — got:\n$screen"
        )
        assertTrue(
            screen.contains("event1Result0.data[\"text\"]"),
            "nested call result must not clash with button chains — got:\n$screen"
        )
        assertFalse(
            screen.contains("pluginResult0"),
            "event chains must not reuse button result vars — got:\n$screen"
        )
        assertTrue(screen.contains("context.getString(R.string.error_event_unavailable, \"sensors.motion\")"), "honest fallback required")
        assertTrue(screen.contains("viewModel.setField(\"response\""), "event set must store the field")
        assertTrue(screen.contains("snackbarHost = { SnackbarHost(snackbarHostState) }"), "snackbar host required")
    }

    @Test
    fun `form done subscription without throttle collects every event`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    events = listOf(
                        EventSubscription(
                            plugin = "tts",
                            event = "done",
                            onEvent = listOf(
                                Action(
                                    type = ActionType.SHOW_SNACKBAR,
                                    message = "Terminó: \${event.text}",
                                ),
                                Action(
                                    type = ActionType.SET,
                                    field = "response",
                                    value = "\${event.text}",
                                ),
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")

        assertTrue(screen.contains("getEvent(\"tts.done\")"), "must collect the done flow — got:\n$screen")
        assertFalse(screen.contains(".sample("), "no throttle declared means no sampling — got:\n$screen")
        assertTrue(
            screen.contains("event0[\"text\"]"),
            "snackbar must read event data — got:\n$screen"
        )
        assertTrue(
            screen.contains("viewModel.setFromResult"),
            "form setStatement must exist for event chains — got:\n$screen"
        )
        // El ViewModel debe declarar el setter aunque no haya botones call:
        // los eventos escriben por él (B4).
        val viewModel = screenFile("TaskFormViewModel.kt")
        assertTrue(
            viewModel.contains("fun setFromResult(`field`: String, `value`: Any?)"),
            "setFromResult must be generated when events write — got:\n$viewModel"
        )
        assertTrue(
            viewModel.contains("\"response\" -> form.entity.copy(response = text.ifBlank { null })"),
            "event set must copy the field — got:\n$viewModel"
        )
    }

    @Test
    fun `detail event set generates setField without call buttons`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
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
                                ),
                            ),
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")
        val viewModel = screenFile("TaskDetailViewModel.kt")

        assertTrue(
            screen.contains("viewModel.setField(\"response\""),
            "detail event set must call setField — got:\n$screen",
        )
        assertTrue(
            viewModel.contains("fun setField(`field`: String, `value`: Any?)"),
            "setField must be generated when events write — got:\n$viewModel",
        )
    }
}
