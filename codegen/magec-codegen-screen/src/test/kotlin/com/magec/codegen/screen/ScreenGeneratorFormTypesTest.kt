package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldRef
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Form con tipos que antes caían en la rama genérica y generaban Kotlin que
 * no compila (B3): `time`, `location`, `relationList`, `decimal`/`boolean`
 * opcionales.
 */
class ScreenGeneratorFormTypesTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "when" to Field(type = FieldType.TIME, optional = true),
                    "where" to Field(type = FieldType.LOCATION, optional = true),
                    "tags" to Field(type = FieldType.RELATION_LIST, optional = true),
                    "ratio" to Field(type = FieldType.DECIMAL, optional = true),
                    "done" to Field(type = FieldType.BOOLEAN, optional = true),
                    "budget" to Field(type = FieldType.CURRENCY, required = true, min = "0", max = "100000"),
                )
            )
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `slider widget renders a Slider bound to the numeric field`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf(
                        "level" to Field(
                            type = FieldType.INT,
                            required = true,
                            min = "1",
                            max = "10",
                            widget = "slider",
                        )
                    )
                )
            ),
            screens = mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(FieldRef.Field("level")),
                )
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val form = screenFile("TaskFormScreen.kt")

        assertTrue(form.contains("Slider("), "slider missing — got:\n$form")
        assertTrue(form.contains("valueRange = 1.0f..10.0f"), "valueRange missing — got:\n$form")
        assertTrue(form.contains("onValueChange = { viewModel.updateLevel(it.toInt()) }"), "binding missing — got:\n$form")
    }

    @Test
    fun `time location and relationList render read-only without typed updaters`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(
                        FieldRef.Field("when"),
                        FieldRef.Field("where"),
                        FieldRef.Field("tags"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")

        // Tres campos sin editor dedicado → tres readOnly, sin updaters tipados.
        assertTrue(
            screen.split("readOnly = true").size - 1 == 3,
            "time/location/relationList must render read-only — got:\n$screen",
        )
        assertFalse(
            screen.contains("viewModel.updateWhen(it)"),
            "LocalTime updater must not receive a raw String — got:\n$screen",
        )
        assertFalse(
            screen.contains("viewModel.updateWhere(it)"),
            "Location updater must not receive a raw String — got:\n$screen",
        )
        assertTrue(
            screen.contains("form.entity.tags?.joinToString(\", \") ?: \"\""),
            "relationList must render its values — got:\n$screen",
        )
    }

    @Test
    fun `nullable decimal and boolean use safe expressions`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(
                        FieldRef.Field("ratio"),
                        FieldRef.Field("done"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")

        assertTrue(
            screen.contains("value = form.entity.ratio?.toString() ?: \"\""),
            "nullable decimal must not print \"null\" — got:\n$screen",
        )
        assertTrue(
            screen.contains("checked = form.entity.done == true"),
            "nullable boolean switch must compare to true — got:\n$screen",
        )
        assertTrue(
            screen.contains("stateDescription = if (form.entity.done == true)"),
            "nullable boolean stateDescription must compare to true — got:\n$screen",
        )
    }

    @Test
    fun `nullable boolean detail row compares to true`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    fields = listOf(FieldRef.Field("done")),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(
            screen.contains("if (item.data.done == true) stringResource(R.string.common_yes)"),
            "detail boolean must compare to true — got:\n$screen",
        )
    }

    @Test
    fun `form validates required and min max on save`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(FieldRef.Field("title"), FieldRef.Field("budget")),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("TaskFormViewModel.kt")
        val screen = screenFile("TaskFormScreen.kt")

        assertTrue(
            viewModel.contains("form.entity.title.isBlank() -> \"Title is required\""),
            "required validation missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("form.entity.budget < 0L -> \"Budget must be at least 0\""),
            "min validation missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("form.entity.budget > 100000L -> \"Budget must be at most 100000\""),
            "max validation missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("_state.update { it.copy(validationMessage = validationError) }"),
            "validation must reach the state — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("return@launch"),
            "invalid form must not save — got:\n$viewModel",
        )
        assertTrue(
            screen.contains("state.validationMessage?.let { message ->"),
            "inline validation message missing — got:\n$screen",
        )
    }

    @Test
    fun `onSave save action with validate false skips validation`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(FieldRef.Field("title"), FieldRef.Field("budget")),
                    onSave = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.SAVE,
                            validate = false,
                        ),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("TaskFormViewModel.kt")

        assertTrue(
            viewModel.contains("val validationError: String? = null"),
            "validate:false must skip the checks — got:\n$viewModel",
        )
        assertFalse(
            viewModel.contains("Title is required"),
            "no field validation should be emitted — got:\n$viewModel",
        )
    }

    @Test
    fun `sel label evaluates against the live record`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    label = "item.id != null ? \"Edit task\" : \"New task\"",
                    fields = listOf(FieldRef.Field("title")),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")

        assertTrue(
            screen.contains("state.form?.entity?.let { item -> ((if ((item.id != null)) \"Edit task\" else \"New task\")) }"),
            "title must evaluate the SEL label — got:\n$screen",
        )
    }

    @Test
    fun `plain and prose labels stay resource based`() {
        val spec = spec(
            mapOf(
                "AForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    label = "Nueva tarea",
                    fields = listOf(FieldRef.Field("title")),
                ),
                "BForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    label = "¿Cómo te llamas?",
                    fields = listOf(FieldRef.Field("title")),
                ),
            )
        )
        ScreenGenerator().generate(spec, tempDir)

        for (name in listOf("AFormScreen.kt", "BFormScreen.kt")) {
            val screen = screenFile(name)
            assertTrue(
                screen.contains("stringResource(R.string.screen_"),
                "literal label must stay a resource — got:\n$screen",
            )
            assertFalse(
                screen.contains("?.let { item ->"),
                "literal label must not evaluate SEL — got:\n$screen",
            )
        }
    }

    @Test
    fun `password field masks input with an accessible reveal toggle`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Cuenta" to Entity(
                    fields = mapOf("pass" to Field(type = FieldType.PASSWORD, required = true))
                )
            ),
            screens = mapOf(
                "CuentaForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Cuenta",
                    fields = listOf(FieldRef.Field("pass")),
                ),
                "CuentaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Cuenta",
                    fields = listOf(FieldRef.Field("pass")),
                ),
                "CuentaWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Cuenta",
                    fields = listOf(FieldRef.Field("pass")),
                    steps = mapOf("Datos" to listOf("pass")),
                ),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val form = screenFile("CuentaFormScreen.kt")

        assertTrue(
            form.contains("visualTransformation = if (passRevealed) VisualTransformation.None else PasswordVisualTransformation()"),
            "password must be masked by default — got:\n$form",
        )
        assertTrue(
            form.contains("var passRevealed by remember { mutableStateOf(false) }"),
            "reveal state must be declared unconditionally — got:\n$form",
        )
        assertTrue(
            form.contains("KeyboardType.Password"),
            "IME must use the password keyboard — got:\n$form",
        )
        assertTrue(
            form.contains("R.string.a11y_show_password") && form.contains("R.string.a11y_hide_password"),
            "reveal button needs labelled states — got:\n$form",
        )
        assertTrue(
            form.contains("TextButton(onClick = { passRevealed = !passRevealed })"),
            "reveal must be a real, labelled control — got:\n$form",
        )

        val detail = screenFile("CuentaDetailScreen.kt")
        assertFalse(
            detail.contains("item.data.pass?.toString()"),
            "detail must never print the password — got:\n$detail",
        )
        assertTrue(
            detail.contains("a11y_password_hidden"),
            "detail should acknowledge a set password without revealing it — got:\n$detail",
        )

        val wizard = screenFile("CuentaWizardScreen.kt")
        assertTrue(
            wizard.contains("var passRevealed by remember { mutableStateOf(false) }"),
            "wizard must declare the reveal state outside the step conditionals — got:\n$wizard",
        )
        assertTrue(
            wizard.contains("PasswordVisualTransformation()"),
            "wizard password must be masked too — got:\n$wizard",
        )
    }
}
