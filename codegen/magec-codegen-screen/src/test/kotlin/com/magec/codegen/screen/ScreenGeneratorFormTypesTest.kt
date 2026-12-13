package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldRef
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
 * Form with types that previously fell into the generic branch and generated Kotlin that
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
    fun `relation dropdowns load options with own launch per collect and init call`() {
        // Regression (toolcheck on device, 2026-12-12): the two collects
        // sequenced in a single launch made the second dropdown never
        // would not load, and the screen never called init() -> both stayed at
        // "Content is loading" forever.
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Project" to Entity(
                    fields = mapOf("name" to Field(type = FieldType.TEXT, required = true))
                ),
                "Task" to Entity(
                    fields = mapOf(
                        "project" to Field(type = FieldType.RELATION, relationTo = "Project", required = true),
                        "tags" to Field(type = FieldType.RELATION_LIST, relationTo = "Project", required = true),
                    )
                ),
            ),
            screens = mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(FieldRef.Field("project"), FieldRef.Field("tags")),
                ),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("TaskFormViewModel.kt")
        val screen = screenFile("TaskFormScreen.kt")

        for (repo in listOf("projectRepo", "tagsRepo")) {
            assertTrue(
                Regex("viewModelScope\\.launch \\{\\s*\\n?\\s*$repo\\.getAll\\(\\)\\.collect").containsMatchIn(viewModel),
                "$repo needs its own launch — got:\n$viewModel",
            )
        }
        assertTrue(screen.contains("viewModel.init()"), "screen must start loading — got:\n$screen")

        // An empty relation table must not be announced as a loading state: on a
        // fresh install the dropdowns said "Content is loading" forever, which a
        // screen reader user reads as "wait". The flow now marks the field loaded,
        // and only the not-yet-emitted case keeps the loading label.
        val uiState = screenFile("TaskFormUiState.kt")
        for (field in listOf("project", "tags")) {
            assertTrue(
                uiState.contains("relationLoaded_$field"),
                "UiState needs a loaded flag for $field — got:\n$uiState",
            )
            assertTrue(
                viewModel.contains("relationLoaded_$field = true"),
                "loader must set the loaded flag for $field — got:\n$viewModel",
            )
            assertTrue(
                screen.contains("${field}Options.isEmpty() && !${field}Loaded"),
                "menu must branch on the loaded flag for $field — got:\n$screen",
            )
        }
        assertTrue(
            screen.contains("R.string.a11y_no_options"),
            "empty-but-loaded dropdowns need the no-options label — got:\n$screen",
        )
    }

    @Test
    fun `decimal slider writes Double because Compose sliders hand Float`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf(
                        "rating" to Field(
                            type = FieldType.DECIMAL,
                            optional = true,
                            min = "0",
                            max = "5",
                            widget = "slider",
                        )
                    )
                )
            ),
            screens = mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(FieldRef.Field("rating")),
                )
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val form = screenFile("TaskFormScreen.kt")

        assertTrue(
            form.contains("onValueChange = { viewModel.updateRating(it.toDouble()) }"),
            "decimal slider must widen the Float of the slider to the Double of the setter - got:\n$form",
        )
    }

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
    fun `location renders editor and relationList multiselects`() {
        val spec = spec(
            mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    fields = listOf(
                        FieldRef.Field("where"),
                        FieldRef.Field("tags"),
                    ),
                ),
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    fields = listOf(FieldRef.Field("tags")),
                ),
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskFormScreen.kt")

        // T5: location is no longer read-only; the only readOnly is the anchor
        // of the multiselector.
        assertTrue(
            screen.split("readOnly = true").size - 1 == 1,
            "only the relationList anchor must be read-only — got:\n$screen",
        )
        assertTrue(
            screen.contains("var whereText by remember { mutableStateOf(\"\") }"),
            "location must render its editor state — got:\n$screen",
        )

        // T3: relationList with VM options, a checkbox per option and a toggle
        // of membership over the current list.
        assertTrue(
            screen.contains("val tagsOptions = state.relationOptions_tags"),
            "relationList must consume the loaded relation options — got:\n$screen",
        )
        assertTrue(
            screen.contains("leadingIcon = { Checkbox(checked = selected, onCheckedChange = null) }"),
            "each option needs a checkbox — got:\n$screen",
        )
        assertTrue(
            screen.contains("viewModel.updateTags(if (opt.id in current) current - opt.id else current + opt.id)"),
            "tapping an option must toggle membership — got:\n$screen",
        )
        assertTrue(
            screen.contains("var tagsExpanded by remember { mutableStateOf(false) }"),
            "dropdown state must be declared unconditionally — got:\n$screen",
        )

        val detail = screenFile("TaskDetailScreen.kt")
        assertTrue(
            detail.contains("state.relationOptions_tags.firstOrNull { it.id == id }?.label ?: id"),
            "detail must render relation labels, not ids — got:\n$detail",
        )
    }

    @Test
    fun `date time and datetime render real Material 3 pickers`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Evento" to Entity(
                    fields = mapOf(
                        "fecha" to Field(type = FieldType.DATE, required = true),
                        "hora" to Field(type = FieldType.TIME, optional = true),
                        "inicio" to Field(type = FieldType.DATETIME, optional = true),
                    )
                )
            ),
            screens = mapOf(
                "EventoForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Evento",
                    fields = listOf(
                        FieldRef.Field("fecha"),
                        FieldRef.Field("hora"),
                        FieldRef.Field("inicio"),
                    ),
                ),
                "EventoWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Evento",
                    fields = listOf(
                        FieldRef.Field("fecha"),
                        FieldRef.Field("hora"),
                        FieldRef.Field("inicio"),
                    ),
                    steps = mapOf("Datos" to listOf("fecha", "hora", "inicio")),
                ),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val form = screenFile("EventoFormScreen.kt")

        // DATE: picker real; required → Cancel (no Clear).
        assertTrue(form.contains("var fechaPicking by remember { mutableStateOf(false) }"), "fecha state missing — got:\n$form")
        assertTrue(form.contains("rememberDatePickerState("), "date picker state missing — got:\n$form")
        assertTrue(form.contains("DatePickerDialog("), "date picker dialog missing — got:\n$form")
        assertTrue(form.contains("viewModel.updateFecha(java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate())"), "date write missing — got:\n$form")
        assertTrue(form.contains("R.string.common_cancel"), "required date must offer cancel — got:\n$form")

        // TIME: picker real; optional → Clear escribe null.
        assertTrue(form.contains("rememberTimePickerState("), "time picker state missing — got:\n$form")
        assertTrue(form.contains("viewModel.updateHora(java.time.LocalTime.of(horaTimeState.hour, horaTimeState.minute))"), "time write missing — got:\n$form")
        assertTrue(form.contains("viewModel.updateHora(null)"), "optional time must be clearable — got:\n$form")

        // DATETIME: two steps combined into an Instant in the device's zone.
        assertTrue(form.contains("var inicioDatePicking by remember { mutableStateOf(false) }"), "datetime date state missing — got:\n$form")
        assertTrue(form.contains("var inicioPendingDate by remember { mutableStateOf<java.time.LocalDate?>(null) }"), "pending date state missing — got:\n$form")
        assertTrue(
            form.contains("viewModel.updateInicio(java.time.ZonedDateTime.of(day, java.time.LocalTime.of(inicioTimeState.hour, inicioTimeState.minute), java.time.ZoneId.systemDefault()).toInstant())"),
            "datetime combine missing — got:\n$form",
        )
        assertTrue(form.contains("inicioDatePicking = false\n"), "date step must hand off to time step — got:\n$form")

        // Wizard: picker states are declared outside the steps (M12b).
        val wizard = screenFile("EventoWizardScreen.kt")
        for (decl in listOf("fechaPicking", "horaPicking", "inicioDatePicking", "inicioTimePicking", "inicioPendingDate")) {
            assertTrue(
                wizard.contains("var $decl by remember {"),
                "wizard must declare $decl unconditionally — got:\n$wizard",
            )
        }
        assertTrue(wizard.contains("DatePickerDialog("), "wizard must render date pickers — got:\n$wizard")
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
    fun `required file enum and relationList are validated as unanswered`() {
        // Toolcheck audit on device (2026-12-12): a required `doc`
        // passed with an empty path, a required enum with "", and a
        // relationList required with emptyList() - saving was blocked
        // only by other fields. All must validate as "unanswered".
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Doc" to Entity(
                    fields = mapOf(
                        "attachment" to Field(type = FieldType.FILE, required = true),
                        "status" to Field(type = FieldType.ENUM, required = true, values = listOf("A", "B")),
                        "tags" to Field(type = FieldType.RELATION_LIST, relationTo = "Doc", required = true),
                    )
                ),
            ),
            screens = mapOf(
                "DocForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Doc",
                    fields = listOf(FieldRef.Field("attachment"), FieldRef.Field("status"), FieldRef.Field("tags")),
                ),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("DocFormViewModel.kt")

        assertTrue(
            viewModel.contains("form.entity.attachment.isBlank() -> \"Attachment is required\""),
            "required file must reject a blank path — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("form.entity.status.isBlank() -> \"Status is required\""),
            "required enum must reject a blank value — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("form.entity.tags.isEmpty() -> \"Tags is required\""),
            "required relationList must reject an empty list — got:\n$viewModel",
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
            form.contains("TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { passRevealed = !passRevealed })"),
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

    @Test
    fun `image and file fields get real system pickers`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Adjunto" to Entity(
                    fields = mapOf(
                        "foto" to Field(type = FieldType.IMAGE, optional = true),
                        "doc" to Field(type = FieldType.FILE, required = true),
                    )
                )
            ),
            screens = mapOf(
                "AdjuntoForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Adjunto",
                    fields = listOf(FieldRef.Field("foto"), FieldRef.Field("doc")),
                ),
                "AdjuntoWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Adjunto",
                    fields = listOf(FieldRef.Field("foto"), FieldRef.Field("doc")),
                    steps = mapOf("Adjuntos" to listOf("foto", "doc")),
                ),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val form = screenFile("AdjuntoFormScreen.kt")

        assertTrue(
            form.contains("val fotoPickLauncher = rememberLauncherForActivityResult("),
            "image needs an unconditional picker launcher — got:\n$form",
        )
        assertTrue(form.contains("GetContent()"), "system content picker missing — got:\n$form")
        assertTrue(
            form.contains("FormMedia.persist(context, picked, com.magec.runtime.form.FormMedia.MAX_IMAGE_BYTES)"),
            "image import must cap size and copy privately — got:\n$form",
        )
        assertTrue(form.contains(".onSuccess { path -> viewModel.updateFoto(path) }"), "image write missing — got:\n$form")
        assertTrue(form.contains("launch(\"image/*\")"), "image launcher must filter images — got:\n$form")
        assertTrue(form.contains("viewModel.updateFoto(null)"), "optional image must be removable — got:\n$form")
        assertTrue(form.contains("MAX_FILE_BYTES"), "file cap missing — got:\n$form")
        assertTrue(form.contains("launch(\"*/*\")"), "file launcher must accept any type — got:\n$form")
        assertFalse(form.contains("viewModel.updateDoc(null)"), "required file must not be clearable — got:\n$form")
        assertTrue(
            form.contains("R.string.a11y_media_import_failed"),
            "import failure must be announced, never silent — got:\n$form",
        )
        assertTrue(
            form.contains("val snackbarHostState = remember { SnackbarHostState() }"),
            "media fields must bring the action runtime — got:\n$form",
        )
        // The file field is shown as text (not as an OutlinedTextField of
        // read-only): a readOnly field announces itself as editable and reports a
        // 35px semantics node (toolcheck sweep, 2026-12-12).
        for (name in listOf("AdjuntoFormScreen.kt", "AdjuntoWizardScreen.kt")) {
            val file = screenFile(name)
            assertTrue(
                Regex("val docDisplay = com\\.magec\\.runtime\\.form\\.FormMedia\\.storedName\\(form\\.entity\\.doc\\)").containsMatchIn(file),
                "$name: file name must be rendered from storedName — got:\n$file",
            )
            assertTrue(file.contains("text = docDisplay,"), "$name: file name must be a Text node — got:\n$file")
            assertFalse(
                file.contains("com.magec.runtime.form.FormMedia.storedName(form.entity.doc),\n                onValueChange"),
                "$name: file display must not be a read-only text field — got:\n$file",
            )
        }
        assertTrue(
            form.contains("snackbarHost = { SnackbarHost(snackbarHostState) },"),
            "snackbar must be mounted — got:\n$form",
        )

        val wizard = screenFile("AdjuntoWizardScreen.kt")
        val launcherAt = wizard.indexOf("val fotoPickLauncher")
        val stepAt = wizard.indexOf("if (currentStep == 0)")
        assertTrue(launcherAt >= 0, "wizard launcher missing — got:\n$wizard")
        assertTrue(
            stepAt < 0 || launcherAt < stepAt,
            "launcher must live outside the step conditionals (M12) — got:\n$wizard",
        )
    }

    @Test
    fun `form call and permission buttons honor visibleIf and enabledIf live`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            plugins = listOf(PluginRef(id = "tts", version = "1.0.0")),
            use = listOf("microphone"),
            entities = mapOf(
                "Nota" to Entity(
                    fields = mapOf(
                        "title" to Field(type = FieldType.TEXT, required = true),
                        "count" to Field(type = FieldType.INT, optional = true),
                    )
                )
            ),
            screens = mapOf(
                "NotaForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Nota",
                    actions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                            visibleIf = "count != empty",
                            enabledIf = "count > 3",
                        ),
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.REQUEST_PERMISSION,
                            permission = "microphone",
                            onSuccess = listOf(
                                com.magec.dsl.model.Action(
                                    type = com.magec.dsl.model.ActionType.SET,
                                    field = "count",
                                    value = "1",
                                )
                            ),
                            visibleIf = "count > 3",
                        ),
                    ),
                ),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val form = screenFile("NotaFormScreen.kt")

        // T6: the condition is evaluated against the live form state.
        assertTrue(
            Regex("if \\(+(state\\.form[^\\n]*count[^\\n]*)\\)? \\{").containsMatchIn(form),
            "visibleIf must wrap the buttons against the live form state — got:\n$form",
        )
        assertTrue(
            Regex("enabled = .*count.*> 3").containsMatchIn(form),
            "enabledIf must gate the call button — got:\n$form",
        )
        // Mutation-check: if SelHelper lost `nullableFields` or the guard
        // ordering lost smart-cast, the Kotlin of a delegated chain
        // (`state.form?.entity?.count`, Int?) no compila.
        assertTrue(
            form.contains("count?.let { lv -> lv > 3 } == true"),
            "nullable ordering must propagate through ?.let — got:\n$form",
        )
        // Dos botones envueltos (call + requestPermission), no uno.
        val wrappers = Regex("if \\(state\\.form|if \\(\\(state\\.form").findAll(form).count()
        assertTrue(wrappers >= 2, "both buttons must honor visibility — got:\n$form")
    }

    @Test
    fun `location editor validates lat-long and offers current location only when use declares it`() {
        fun specWith(use: List<String>) = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            use = use,
            entities = mapOf(
                "Lugar" to Entity(
                    fields = mapOf("punto" to Field(type = FieldType.LOCATION, required = true))
                )
            ),
            screens = mapOf(
                "LugarForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Lugar",
                    fields = listOf(FieldRef.Field("punto")),
                ),
            ),
        )

        ScreenGenerator().generate(specWith(emptyList()), tempDir)
        val bare = screenFile("LugarFormScreen.kt")
        assertTrue(
            bare.contains("var puntoText by remember { mutableStateOf(\"\") }"),
            "text state must be declared unconditionally — got:\n$bare",
        )
        assertTrue(
            bare.contains("com.magec.runtime.form.LocationCurrent.parse(input)?.let { viewModel.updatePunto(it) }"),
            "typed input must write only valid coordinates — got:\n$bare",
        )
        assertTrue(
            bare.contains("LocationCurrent.matchesText(form.entity.punto, puntoText)"),
            "external value changes must resync the editor — got:\n$bare",
        )
        assertFalse(
            bare.contains("common_use_current_location"),
            "no location permission declared → no current-location button — got:\n$bare",
        )
        assertFalse(bare.contains("LocPermLauncher"), "no launcher without declared use token — got:\n$bare")

        ScreenGenerator().generate(specWith(listOf("location")), tempDir)
        val withLoc = screenFile("LugarFormScreen.kt")
        assertTrue(
            withLoc.contains("val puntoLocPermLauncher = rememberLauncherForActivityResult("),
            "declared use:[location] needs a real permission launcher — got:\n$withLoc",
        )
        assertTrue(withLoc.contains("RequestPermission()"), "permission contract missing — got:\n$withLoc")
        assertTrue(
            withLoc.contains("launch(\"android.permission.ACCESS_FINE_LOCATION\")"),
            "button must request the fine-location permission when ungranted — got:\n$withLoc",
        )
        assertTrue(
            withLoc.contains("LocationCurrent.fetch(context)"),
            "fetch must be real — got:\n$withLoc",
        )
        assertTrue(
            withLoc.contains("R.string.a11y_location_denied"),
            "denial must be announced, never silent — got:\n$withLoc",
        )
        assertTrue(
            withLoc.contains("viewModel.updatePunto(loc)"),
            "fetched fix must be written to the field — got:\n$withLoc",
        )
    }
}
