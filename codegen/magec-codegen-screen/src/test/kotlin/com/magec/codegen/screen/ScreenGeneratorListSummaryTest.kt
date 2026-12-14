package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.SummaryConfig
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * List summaries with real values (DSL-7): previously only `count`
 * updated and the rest stayed at 0 forever.
 */
class ScreenGeneratorListSummaryTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(summary: Map<String, SummaryConfig>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "amount" to Field(type = FieldType.INT, optional = true),
                    "price" to Field(type = FieldType.DECIMAL, required = true),
                )
            )
        ),
        screens = mapOf(
            "TaskList" to Screen(
                type = ScreenType.LIST,
                entity = "Task",
                summary = summary,
            ),
        ),
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `sum avg and count summaries are updated with real values`() {
        val spec = spec(
            mapOf(
                "count" to SummaryConfig(label = "Total", expression = "count(tasks)"),
                "total" to SummaryConfig(label = "Suma", expression = "sum(tasks, amount)"),
                "media" to SummaryConfig(label = "Media", expression = "avg(tasks, amount)"),
                "precio" to SummaryConfig(label = "Precio", expression = "sum(tasks, price)"),
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("TaskListViewModel.kt")
        val uiState = screenFile("TaskListUiState.kt")

        assertTrue(viewModel.contains("count = items.size.toLong()"), "count missing — got:\n$viewModel")
        assertTrue(
            viewModel.contains("total = items.sumOf { it.amount ?: 0 }.toLong()"),
            "sum summary missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("media = if (items.isEmpty()) 0L else items.map { it.amount ?: 0 }.average().toLong()"),
            "avg summary missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("precio = items.sumOf { it.price }.toLong()"),
            "decimal sum summary missing — got:\n$viewModel",
        )
        assertTrue(uiState.contains("total: Long = 0L"), "summary prop missing in UiState — got:\n$uiState")
        assertTrue(uiState.contains("media: Long = 0L"), "summary prop missing in UiState — got:\n$uiState")
    }

    @Test
    fun `summary value is one semantic node with label and value`() {
        val spec = spec(
            mapOf("count" to SummaryConfig(label = "Total", expression = "count(tasks)"))
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskListScreen.kt")

        assertTrue(
            screen.contains("clearAndSetSemantics { contentDescription = context.getString(R.string.a11y_stat_value"),
            "summary must clear child semantics and expose one label-value description — got:\n$screen",
        )
    }

    @Test
    fun `count summary does not duplicate the built-in prop`() {
        val spec = spec(
            mapOf("count" to SummaryConfig(label = "Total", expression = "count(tasks)"))
        )
        ScreenGenerator().generate(spec, tempDir)
        val uiState = screenFile("TaskListUiState.kt")

        assertTrue(
            uiState.split("count: Long").size - 1 == 1,
            "count must be declared exactly once — got:\n$uiState",
        )
    }

    @Test
    fun `where conditions filter the items before aggregating`() {
        val spec = spec(
            mapOf(
                "mes" to SummaryConfig(label = "Mes", expression = "sum(tasks where amount > 0, amount)"),
                "activos" to SummaryConfig(label = "Activos", expression = "count(tasks where amount > 0)"),
                "media" to SummaryConfig(label = "Media", expression = "avg(tasks where amount > 0, amount)"),
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("TaskListViewModel.kt")

        assertTrue(
            viewModel.contains("mes = items.filter { (it.amount?.let { lv -> lv > 0 } == true) }.sumOf { it.amount ?: 0 }.toLong()"),
            "sum with where missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("activos = items.filter { (it.amount?.let { lv -> lv > 0 } == true) }.size.toLong()"),
            "count with where missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("run { val filtered = items.filter { (it.amount?.let { lv -> lv > 0 } == true) }; if (filtered.isEmpty()) 0L else filtered.map { it.amount ?: 0 }.average().toLong() }"),
            "avg with where missing — got:\n$viewModel",
        )
    }
}
