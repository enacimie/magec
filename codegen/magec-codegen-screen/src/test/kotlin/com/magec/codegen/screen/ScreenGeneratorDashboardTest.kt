package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.FilterConfig
import com.magec.dsl.model.FilterType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.Widget
import com.magec.dsl.model.WidgetKind
import com.magec.dsl.model.WidgetType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * List filters (chip cycling values) and the dashboard's `isLoading`
 * (turned off with real data, not before it arrives).
 */
class ScreenGeneratorDashboardTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "amount" to Field(type = FieldType.INT, optional = true),
                    "status" to Field(type = FieldType.ENUM, optional = true, values = listOf("Open", "Done")),
                    "due" to Field(type = FieldType.DATE, optional = true),
                )
            )
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `filter chip cycles through values and clears at the end`() {
        val spec = spec(
            mapOf(
                "TaskList" to Screen(
                    type = ScreenType.LIST,
                    entity = "Task",
                    filter = listOf(FilterConfig(field = "status", type = FilterType.CHIPS)),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskListScreen.kt")

        assertTrue(screen.contains("val options = listOf(\"Open\", \"Done\")"), "options missing — got:\n$screen")
        assertTrue(screen.contains("val index = options.indexOf(current)"), "index missing — got:\n$screen")
        assertTrue(
            screen.contains("val next = if (index == -1) options.first() else if (index == options.size - 1) options.last() else options[index + 1]"),
            "cycle missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("state.activeFilters[\"status\"]?.let { \": \" + it }"),
            "active value must show in the label — got:\n$screen",
        )
    }

    @Test
    fun `dashboard turns loading off with real data inside each collect`() {
        val spec = spec(
            mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(type = WidgetType.STAT, entity = "Task", label = "Tareas", expression = "count(tasks)"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("StatsViewModel.kt")

        assertTrue(
            viewModel.contains("_state.update { it.copy(tareas = items.size.toLong()) }"),
            "stat update missing — got:\n$viewModel",
        )
        // isLoading turns off inside the collect, after the update with data.
        val statUpdateAt = viewModel.indexOf("it.copy(tareas = items.size.toLong())")
        val loadingOffAt = viewModel.indexOf("it.copy(isLoading = false)")
        assertTrue(loadingOffAt > statUpdateAt, "loading must turn off after data arrives — got:\n$viewModel")
        // The immediate turn-off (outside collect) no longer exists: the only
        // appearance is the one inside the collect.
        val afterLastCollect = viewModel.substringAfterLast("getAll().collect")
        assertTrue(
            afterLastCollect.contains("isLoading = false"),
            "loading=false must live inside the collect — got:\n$viewModel",
        )
    }

    @Test
    fun `list widget applies its sort before take(limit)`() {
        val spec = spec(
            mapOf(
                "Recent" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(
                            type = WidgetType.LIST,
                            entity = "Task",
                            label = "Recientes",
                            limit = 5,
                            sort = "amount desc",
                        ),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("RecentViewModel.kt")

        assertTrue(
            viewModel.contains("items.sortedWith(compareByDescending(nullsLast()) { it.amount })"),
            "descending sort missing — got:\n$viewModel",
        )
        val sortAt = viewModel.indexOf("sortedWith")
        val takeAt = viewModel.indexOf("take(5)")
        assertTrue(sortAt in 0 until takeAt, "sort must precede take(limit) — got:\n$viewModel")
    }

    @Test
    fun `toggle and dateRange filters emit real controls and VM application`() {
        val spec = spec(
            mapOf(
                "TaskList" to Screen(
                    type = ScreenType.LIST,
                    entity = "Task",
                    filter = listOf(
                        FilterConfig(field = "status", type = FilterType.CHIPS),
                        FilterConfig(field = "due", type = FilterType.DATE_RANGE),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("TaskListScreen.kt")
        val viewModel = screenFile("TaskListViewModel.kt")

        // T9: two ISO fields with keys "<field>.from"/"<field>.to".
        assertTrue(
            screen.contains("state.activeFilters[\"due.from\"] ?: \"\""),
            "from bound missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("viewModel.setDateBound(\"due.to\", it)"),
            "to bound must write through the VM — got:\n$screen",
        )
        // The VM applies the inclusive range by parsing ISO.
        assertTrue(
            viewModel.contains("java.time.LocalDate.parse(raw)"),
            "range parsing in VM missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("d >= from") && viewModel.contains("d <= to"),
            "inclusive bounds missing — got:\n$viewModel",
        )
        // An empty or invalid bound does not hide the whole list.
        assertTrue(
            viewModel.contains("if (from != null) result = result.filter"),
            "invalid bound must not filter everything away — got:\n$viewModel",
        )
    }

    @Test
    fun `chart aggregates count per group without value and sums with it`() {
        val spec = spec(
            mapOf(
                "Counted" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(type = WidgetType.CHART, kind = WidgetKind.PIE, entity = "Task", groupBy = "status", label = "Recuentos"),
                    ),
                ),
                "Summed" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(type = WidgetType.CHART, kind = WidgetKind.BAR, entity = "Task", groupBy = "status", value = "amount", label = "Importes"),
                    ),
                ),
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val counted = screenFile("CountedViewModel.kt")
        val summed = screenFile("SummedViewModel.kt")

        assertTrue(
            counted.contains("mapValues { (_, group) -> group.size.toLong() }"),
            "no-value chart must count records per group - got:\n$counted",
        )
        assertTrue(
            !counted.contains("it.amount as? Number"),
            "no-value chart must not reference the removed silent amount fallback - got:\n$counted",
        )
        assertTrue(
            summed.contains("mapValues { (_, group) -> group.sumOf { (it.amount as? Number)?.toLong() ?: 0L } }"),
            "value chart must keep the numeric sum - got:\n$summed",
        )
    }

    @Test
    fun `chart kinds render distinct graphics and titled list widgets`() {
        val spec = spec(
            mapOf(
                "Charts" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(type = WidgetType.CHART, kind = WidgetKind.BAR, entity = "Task", groupBy = "status", value = "amount", label = "Barras"),
                        Widget(type = WidgetType.CHART, kind = WidgetKind.LINE, entity = "Task", groupBy = "status", value = "amount", label = "Linea"),
                        Widget(type = WidgetType.CHART, kind = WidgetKind.PIE, entity = "Task", groupBy = "status", value = "amount", label = "Pastel"),
                        Widget(type = WidgetType.LIST, entity = "Task", label = "Recientes"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("ChartsScreen.kt")

        // T16: each kind draws something different (before: identical rows).
        assertTrue(screen.contains("RoundedCornerShape(7.dp)"), "bar graphics missing — got:\n$screen")
        assertTrue(screen.contains("drawPath(chartPath"), "line graphics missing — got:\n$screen")
        assertTrue(screen.contains("drawArc(color = piePalette"), "pie graphics missing — got:\n$screen")
        assertTrue(screen.contains("val chartColor = MaterialTheme.colorScheme.primary"), "line color must be hoisted (DrawScope isn't composable) — got:\n$screen")
        assertTrue(screen.contains("common_chart_pie"), "pie needs an a11y contentDescription — got:\n$screen")
        // Accessible legends label+value (+% on pie).
        assertTrue(
            screen.contains("contentDescription = \"${'$'}label: ${'$'}value\""),
            "legend semantics missing — got:\n$screen",
        )
        assertTrue(screen.contains("(value * 100 / pastelTotal)"), "pie percentages missing — got:\n$screen")
        // List widget with a real title (title in Task is required -> no `?:`).
        assertTrue(screen.contains("headlineContent = { Text(item.title) }"), "list title field missing — got:\n$screen")
        // graphics imports conditioned on dashboards with charts.
        assertTrue(screen.contains("import androidx.compose.foundation.Canvas"), "canvas import missing — got:\n$screen")
    }

    @Test
    fun `stat widgets honor the where clause of their expression`() {
        val spec = spec(
            mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(
                            type = WidgetType.STAT,
                            entity = "Task",
                            label = "Hechas",
                            expression = "count(tasks where status == \"Done\")",
                        ),
                        Widget(
                            type = WidgetType.STAT,
                            entity = "Task",
                            label = "Abiertas",
                            expression = "sum(tasks where status != \"Done\")",
                            value = "amount",
                        ),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("StatsViewModel.kt")

        // T26: the where is no longer ignored (before: count = items.size and sum without filter).
        assertTrue(
            viewModel.contains("items.filter { (it.status == \"Done\") }.size.toLong()"),
            "count-where must filter — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("items.filter { (it.status != \"Done\") }.sumOf"),
            "sum-where must filter — got:\n$viewModel",
        )
    }

    @Test
    fun `widget where comparisons guard nullable fields`() {
        // Regression (taskflow, 2026-12-12): `dueDate < today` on a field
        // optional generaba `(it.dueDate < LocalDate.now())` y no compilaba.
        val spec = spec(
            mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(type = WidgetType.STAT, entity = "Task", label = "Vencidas", expression = "count(tasks where due < today)"),
                        Widget(type = WidgetType.STAT, entity = "Task", label = "Altas", expression = "count(tasks where amount > 100)"),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val viewModel = screenFile("StatsViewModel.kt")

        assertTrue(
            viewModel.contains("it.due?.let { lv -> lv < java.time.LocalDate.now() } == true"),
            "date ordering must be null-guarded — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("it.amount?.let { lv -> lv > 100 } == true"),
            "int ordering must be null-guarded — got:\n$viewModel",
        )
        assertFalse(
            viewModel.contains("it.due < "),
            "bare ordering on nullable field leaked — got:\n$viewModel",
        )
    }
}
