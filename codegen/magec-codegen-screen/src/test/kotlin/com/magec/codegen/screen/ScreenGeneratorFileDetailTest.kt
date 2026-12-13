package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Detail of `file` fields (T27): readable name instead of raw path, button
 * "Open" with an intent via [com.magec.runtime.form.FormMedia.open] and a snackbar
 * for the failure; the screen activates its feedback runtime only when there are
 * any visible `file`.
 */
class ScreenGeneratorFileDetailTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(withFile: Boolean) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Doc" to Entity(
                fields = buildMap {
                    put("name", Field(type = FieldType.TEXT, required = true))
                    if (withFile) put("pdf", Field(type = FieldType.FILE, optional = true))
                },
            ),
        ),
        screens = mapOf(
            "DocDetail" to Screen(
                type = ScreenType.DETAIL,
                entity = "Doc",
                fields = if (withFile)
                    listOf(com.magec.dsl.model.FieldRef.Field("name"), com.magec.dsl.model.FieldRef.Field("pdf"))
                else listOf(com.magec.dsl.model.FieldRef.Field("name")),
            ),
        ),
    )

    private fun screenFile(name: String = "DocDetail") =
        tempDir.resolve("com/example/app/generated/screen/${name}Screen.kt").toFile().readText()

    @Test
    fun `file field renders stored name plus open button with honest failure`() {
        ScreenGenerator().generate(spec(withFile = true), tempDir)
        val screen = screenFile()

        assertTrue(
            screen.contains("FormMedia.storedName(pdfPath)"),
            "detail must show the stored name, not the raw path — got:\n$screen",
        )
        assertFalse(
            Regex("""DetailRow\(label = [^\n]*pdf""").containsMatchIn(screen) &&
                screen.contains("item.data.pdf?.toString()"),
            "raw path must not be printed — got:\n$screen",
        )
        assertTrue(
            screen.contains("FormMedia.open(context, pdfPath)"),
            "open button must call the real intent helper — got:\n$screen",
        )
        assertTrue(
            screen.contains("snackbarHostState.showSnackbar(failure)"),
            "open failure must be announced, never silent — got:\n$screen",
        )
        assertTrue(screen.contains("action_open_file"), "button label resource missing")
        assertTrue(
            screen.contains("val actionScope = rememberCoroutineScope()"),
            "file-only detail still needs the feedback runtime declared — got:\n$screen",
        )
        assertTrue(screen.contains("SnackbarHost(snackbarHostState)"), "snackbar host missing")
        assertTrue(screen.contains("import kotlinx.coroutines.launch"), "launch import gate missed")
    }

    @Test
    fun `detail without file fields keeps no snackbar machinery`() {
        ScreenGenerator().generate(spec(withFile = false), tempDir)
        val screen = screenFile()

        assertFalse(
            screen.contains("val snackbarHostState"),
            "plain detail must not declare feedback runtime — got:\n$screen",
        )
    }

    @Test
    fun `media and dialog buttons enforce the 48dp target`() {
        val formSpec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Doc" to Entity(
                    fields = mapOf(
                        "pdf" to Field(type = FieldType.FILE, optional = true),
                        "fecha" to Field(type = FieldType.DATE, optional = true),
                        "pass" to Field(type = FieldType.PASSWORD, required = true),
                    ),
                ),
            ),
            screens = mapOf("DocForm" to Screen(type = ScreenType.FORM, entity = "Doc")),
        )
        ScreenGenerator().generate(formSpec, tempDir)
        val form = tempDir.resolve("com/example/app/generated/screen/DocFormScreen.kt").toFile().readText()

        // No generated button may depend on the component's minimum:
        // all carry their own (Material 3 does not apply 48dp to TextButton).
        Regex("""\b(TextButton|OutlinedButton|Button)\(onClick""").findAll(form).forEach { m ->
            throw AssertionError("button without explicit heightIn(min = 48.dp): ${m.value}")
        }
        assertTrue(form.contains("TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick"))
        assertTrue(form.contains("OutlinedButton(modifier = Modifier.heightIn(min = 48.dp), onClick"))
    }
}
