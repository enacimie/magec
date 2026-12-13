package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Navigation
import com.magec.dsl.model.NavigationType
import com.magec.dsl.model.RouteConfig
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Contract of the tap on list items: the `/id` is emitted only if the destination
 * is a detail that declares exactly one param. Previously it was unconditional and
 * navigating to "route/id" without a placeholder matched no destination in
 * runtime; without detail the list is flat (no false affordance).
 */
class ScreenGeneratorListNavigationTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(routes: Map<String, RouteConfig>, withDetail: Boolean = true): AppSpec {
        val screens = mutableMapOf(
            "TaskList" to Screen(type = ScreenType.LIST, entity = "Task"),
            "TaskForm" to Screen(type = ScreenType.FORM, entity = "Task"),
        )
        if (withDetail) {
            screens["TaskDetail"] = Screen(type = ScreenType.DETAIL, entity = "Task")
        }
        return AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))
                )
            ),
            screens = screens,
            navigation = Navigation(
                start = "TaskList",
                type = NavigationType.STACK,
                routes = routes,
            ),
        )
    }

    private fun listScreen() =
        tempDir.resolve("com/example/app/generated/screen/TaskListScreen.kt").toFile().readText()

    @Test
    fun `item navigates with id when the detail route declares one param`() {
        ScreenGenerator().generate(
            spec(routes = mapOf("TaskDetail" to RouteConfig(screen = "TaskDetail", params = mapOf("id" to "string")))),
            tempDir,
        )
        val screen = listScreen()
        assertTrue(
            screen.contains(".clickable { onNavigate(\"TaskDetail\" + \"/\" + item.id) }"),
            "tap with /id missing — got:\n$screen",
        )
    }

    @Test
    fun `item has no tap when no detail route resolves`() {
        ScreenGenerator().generate(
            spec(routes = mapOf("TaskForm" to RouteConfig(screen = "TaskForm")), withDetail = false),
            tempDir,
        )
        val screen = listScreen()
        assertFalse(
            screen.contains(".clickable { onNavigate"),
            "plain list must not offer a tap that goes nowhere — got:\n$screen",
        )
    }
}
