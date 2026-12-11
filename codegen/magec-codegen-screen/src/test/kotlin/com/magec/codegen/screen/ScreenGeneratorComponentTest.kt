package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.ComponentRef
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldRef
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.PluginRef
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Componentes embebidos (F4): render en orden del YAML dentro de form y
 * detail, con escritura al campo y valor vivo para `selected`.
 */
class ScreenGeneratorComponentTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        plugins = listOf(PluginRef(id = "palette", version = "1.0.0")),
        entities = mapOf(
            "Nota" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "color" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = screens,
    )

    private fun paletteComponent() = FieldRef.Component(
        ComponentRef(
            plugin = "palette",
            component = "swatches",
            props = mapOf("field" to "color", "columns" to "2"),
        )
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `form renders fields and palette in yaml order with live selected`() {
        val spec = spec(
            mapOf(
                "NotaForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Nota",
                    fields = listOf(FieldRef.Field("title"), paletteComponent()),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaFormScreen.kt")

        val titleAt = screen.indexOf("value = form.entity.title")
        val paletteAt = screen.indexOf("getComponent(\"palette/swatches\")")
        assertTrue(titleAt >= 0, "title editor missing — got:\n$screen")
        assertTrue(paletteAt > titleAt, "palette must render after title (yaml order) — got:\n$screen")
        assertTrue(screen.contains("\"field\" to \"color\""), "static props missing — got:\n$screen")
        assertTrue(screen.contains("\"columns\" to \"2\""), "static props missing — got:\n$screen")
        assertTrue(
            screen.contains("\"selected\" to (state.form?.entity?.color?.toString() ?: \"\")"),
            "selected must follow the live field value — got:\n$screen"
        )
        assertTrue(
            screen.contains("viewModel.setFromResult(\"color\", value)"),
            "select must write the form field — got:\n$screen"
        )
        assertTrue(
            screen.contains("stringResource(R.string.error_component_unavailable, \"palette/swatches\")"),
            "honest fallback required — got:\n$screen"
        )
    }

    @Test
    fun `detail renders component writing through setField`() {
        val spec = spec(
            mapOf(
                "NotaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Nota",
                    fields = listOf(paletteComponent(), FieldRef.Field("title")),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaDetailScreen.kt")

        val paletteAt = screen.indexOf("getComponent(\"palette/swatches\")")
        val titleAt = screen.indexOf("item.data.title")
        assertTrue(paletteAt >= 0, "palette missing — got:\n$screen")
        assertTrue(titleAt > paletteAt, "palette must render before title (yaml order) — got:\n$screen")
        assertTrue(
            screen.contains("viewModel.setField(\"color\", value)"),
            "select must write through setField — got:\n$screen"
        )
        assertTrue(
            screen.contains("\"selected\" to (item.data.color?.toString() ?: \"\")"),
            "selected must follow the record value — got:\n$screen"
        )
    }

    @Test
    fun `wizard renders embedded component after its field inside the step`() {
        val spec = spec(
            mapOf(
                "NotaWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Nota",
                    fields = listOf(FieldRef.Field("title"), FieldRef.Field("color"), paletteComponent()),
                    steps = mapOf("Texto" to listOf("title"), "Color" to listOf("color")),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaWizardScreen.kt")

        val stepColorAt = screen.indexOf("if (currentStep == 1)")
        val fieldAt = screen.indexOf("value = form.entity.color")
        val paletteAt = screen.indexOf("getComponent(\"palette/swatches\")")
        assertTrue(stepColorAt >= 0, "step 1 missing — got:\n$screen")
        assertTrue(paletteAt > stepColorAt, "component must live inside its step — got:\n$screen")
        assertTrue(paletteAt > fieldAt, "component must render after its field — got:\n$screen")
        assertTrue(
            screen.contains("viewModel.setFromResult(\"color\", value)"),
            "select must write the form field — got:\n$screen"
        )
        assertTrue(
            screen.contains("\"selected\" to (state.form?.entity?.color?.toString() ?: \"\")"),
            "selected must follow the live value — got:\n$screen"
        )
    }
}
