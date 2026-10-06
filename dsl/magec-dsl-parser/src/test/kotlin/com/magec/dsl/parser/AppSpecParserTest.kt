package com.magec.dsl.parser

import com.magec.dsl.model.Backend
import com.magec.dsl.model.ComponentRef
import com.magec.dsl.model.FieldRef
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class AppSpecParserTest {

    private val parser = AppSpecParser()
    private val fixturesDir = File("../../test-fixtures/dsl-samples")

    @Test
    fun `parses minimal yaml`() {
        val yaml = File(fixturesDir, "minimal.yaml").readText()
        val result = parser.parse(yaml)
        result.exceptionOrNull()?.let { println("PARSE ERROR: ${it.message} / ${it.cause?.message} / ${it.cause?.cause?.message}") }
        assertTrue(result.isSuccess)

        val spec = result.getOrThrow()
        assertEquals("1.0", spec.schema)
        assertEquals("Minimal", spec.app.name)
        assertEquals("com.example.minimal", spec.app.id)
        assertEquals(1, spec.entities.size)
        assertTrue(spec.entities.containsKey("Task"))
        assertEquals(2, spec.screens.size)
    }

    @Test
    fun `parses full-featured yaml`() {
        val yaml = File(fixturesDir, "full-featured.yaml").readText()
        val result = parser.parse(yaml)
        assertTrue(result.isSuccess)

        val spec = result.getOrThrow()
        assertEquals("Expenses", spec.app.name)
        assertEquals("com.example.expenses", spec.app.id)
        assertEquals(Backend.REST, spec.data?.backend)
        assertEquals(1, spec.entities.size)
        assertEquals(5, spec.screens.size)
        assertEquals(2, spec.secrets.size)
        assertEquals(3, spec.rules.size)
        assertEquals(2, spec.settings.size)
        assertNotNull(spec.navigation)
        assertEquals(3, spec.navigation?.tabs?.size)
    }

    @Test
    fun `parses entity fields correctly`() {
        val yaml = File(fixturesDir, "full-featured.yaml").readText()
        val spec = parser.parse(yaml).getOrThrow()

        val expense = spec.entities["Expense"]!!
        assertEquals(FieldType.CURRENCY, expense.fields["amount"]?.type)
        assertEquals(FieldType.ENUM, expense.fields["category"]?.type)
        assertEquals(listOf("Food", "Transport", "Home", "Leisure"), expense.fields["category"]?.values)
        assertEquals(FieldType.DATE, expense.fields["date"]?.type)
        assertEquals(FieldType.LONG_TEXT, expense.fields["note"]?.type)
        assertEquals(FieldType.IMAGE, expense.fields["photo"]?.type)
        assertEquals("amount * 1.21", expense.fields["total"]?.computed)
    }

    @Test
    fun `parses screen types correctly`() {
        val yaml = File(fixturesDir, "full-featured.yaml").readText()
        val spec = parser.parse(yaml).getOrThrow()

        assertEquals(ScreenType.LIST, spec.screens["Home"]?.type)
        assertEquals(ScreenType.FORM, spec.screens["ExpenseForm"]?.type)
        assertEquals(ScreenType.DETAIL, spec.screens["ExpenseDetail"]?.type)
        assertEquals(ScreenType.DASHBOARD, spec.screens["Summary"]?.type)
        assertEquals(ScreenType.SETTINGS, spec.screens["Settings"]?.type)
    }

    @Test
    fun `rejects invalid yaml syntax`() {
        val result = parser.parse("not: [valid: yaml: {{{")
        assertTrue(result.isFailure)
    }

    @Test
    fun `rejects missing required fields`() {
        val yaml = File(fixturesDir, "invalid-missing-id.yaml").readText()
        val result = parser.parse(yaml)
        assertTrue(result.isFailure)
    }

    @Test
    fun `rejects invalid field type`() {
        val yaml = File(fixturesDir, "invalid-wrong-type.yaml").readText()
        val result = parser.parse(yaml)
        assertTrue(result.isFailure)
    }

    @Test
    fun `parses mixed fields with plain names and components`() {
        val yaml = """
            schema: "1.0"
            app: {name: T, id: com.example.t, version: "1.0.0", versionCode: 1}
            entities:
              Nota:
                fields:
                  title: {type: text}
                  color: {type: text, optional: true}
            screens:
              NotaForm:
                type: form
                entity: Nota
                fields:
                  - title
                  - component: {plugin: palette, component: swatches, props: {field: color, columns: "2"}}
            navigation: {start: NotaForm, type: stack}
        """.trimIndent()
        val result = parser.parse(yaml)
        assertTrue(result.isSuccess, "parse failed: ${result.exceptionOrNull()?.message}")

        val fields = result.getOrThrow().screens.getValue("NotaForm").fields
        assertEquals(2, fields.size)
        assertEquals(FieldRef.Field("title"), fields[0])
        val component = fields[1] as FieldRef.Component
        assertEquals("palette", component.component.plugin)
        assertEquals("swatches", component.component.component)
        assertEquals(mapOf("field" to "color", "columns" to "2"), component.component.props)
        assertEquals("palette/swatches", component.component.fullId())
    }

    @Test
    fun `numeric field entries parse as names and fail validation`() {
        val yaml = """
            schema: "1.0"
            app: {name: T, id: com.example.t, version: "1.0.0", versionCode: 1}
            entities:
              Nota:
                fields:
                  title: {type: text}
            screens:
              NotaForm:
                type: form
                entity: Nota
                fields:
                  - title
                  - 42
            navigation: {start: NotaForm, type: stack}
        """.trimIndent()
        val result = parser.parse(yaml)
        assertTrue(result.isSuccess, "parse is lenient; validation reports bad names")
        assertEquals(
            FieldRef.Field("42"),
            result.getOrThrow().screens.getValue("NotaForm").fields[1],
        )
    }

    @Test
    fun `parseFile returns failure for a missing file`() {
        val result = parser.parseFile(File(fixturesDir, "does-not-exist.yaml"))
        assertTrue(result.isFailure, "missing file must be a Result failure, not a throw")
        assertTrue(
            result.exceptionOrNull()?.message?.contains("Cannot read") == true,
            "got: ${result.exceptionOrNull()?.message}",
        )
    }

    @Test
    fun `field ref round-trips through yaml`() {
        val original = listOf(
            FieldRef.Field("title"),
            FieldRef.Component(
                ComponentRef(
                    plugin = "palette",
                    component = "swatches",
                    props = mapOf("field" to "color"),
                )
            ),
        )
        val encoded = com.charleskorn.kaml.Yaml.default.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(FieldRef.serializer()),
            original,
        )
        val decoded = com.charleskorn.kaml.Yaml.default.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(FieldRef.serializer()),
            encoded,
        )
        assertEquals(original, decoded)
    }

    @Test
    fun `component entry as scalar fails with a clear message`() {
        val yaml = """
            schema: "1.0"
            app: {name: T, id: com.example.t, version: "1.0.0", versionCode: 1}
            entities:
              Nota:
                fields:
                  title: {type: text}
            screens:
              NotaForm:
                type: form
                entity: Nota
                fields:
                  - component: swatches
            navigation: {start: NotaForm, type: stack}
        """.trimIndent()
        val result = parser.parse(yaml)
        assertTrue(result.isFailure, "a scalar 'component' must not parse")
    }
}