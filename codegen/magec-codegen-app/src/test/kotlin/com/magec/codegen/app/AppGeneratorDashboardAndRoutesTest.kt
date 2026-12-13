package com.magec.codegen.app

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
import com.magec.dsl.model.Rounding
import com.magec.dsl.model.Theme
import com.magec.dsl.model.Widget
import com.magec.dsl.model.WidgetType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Multi-entity dashboard DI (B5) and parameterized routes that were not
 * llaman `id` (B6).
 */
class AppGeneratorDashboardAndRoutesTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>, navigation: Navigation?) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))),
            "Note" to Entity(fields = mapOf("body" to Field(type = FieldType.TEXT, required = true))),
        ),
        screens = screens,
        navigation = navigation,
    )

    private fun file(path: String) = tempDir.resolve(path).toFile().readText()

    @Test
    fun `theme rounding maps to a corner radius`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            theme = Theme(primary = "#123456", secondary = "#654321", rounding = Rounding.LARGE),
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT)))),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task")),
        )
        AppGenerator().generate(spec, tempDir)
        val theme = file("com/example/app/generated/theme/Theme.kt")
        assertTrue(theme.contains("cornerRadius = 16f"), "rounding must map to a radius — got:\n$theme")
    }

    @Test
    fun `rail navigation emits a real NavigationRail with the tabs`() {
        val spec = spec(
            mapOf(
                "Home" to Screen(type = ScreenType.LIST, entity = "Task"),
                "Notes" to Screen(type = ScreenType.LIST, entity = "Note"),
            ),
            Navigation(
                start = "Home",
                type = NavigationType.RAIL,
                tabs = listOf(
                    com.magec.dsl.model.TabConfig(label = "Inicio", icon = "home", route = "Home"),
                    com.magec.dsl.model.TabConfig(label = "Notas", icon = "list", route = "Notes"),
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val nav = file("com/example/app/generated/nav/NavGraph.kt")

        // T8: rail is no longer blocked; a real rail with per-tab items.
        assertTrue(nav.contains("NavigationRail {"), "rail missing — got:\n$nav")
        assertTrue(nav.contains("NavigationRailItem("), "rail items missing — got:\n$nav")
        assertTrue(nav.contains("selected = currentRoute == \"Home\""), "selection missing — got:\n$nav")
        assertTrue(
            nav.contains("popUpTo(navController.graph.startDestinationId) { saveState = true }"),
            "rail navigation must keep tab backstack semantics — got:\n$nav",
        )
        assertTrue(nav.contains("Row(modifier = Modifier.fillMaxSize()) {"), "rail row scaffold missing — got:\n$nav")
        assertTrue(nav.contains("import androidx.compose.material3.NavigationRail"), "rail import missing — got:\n$nav")
    }

    @Test
    fun `drawer navigation emits a ModalNavigationDrawer with the tabs`() {
        val spec = spec(
            mapOf(
                "Home" to Screen(type = ScreenType.LIST, entity = "Task"),
                "Notes" to Screen(type = ScreenType.LIST, entity = "Note"),
            ),
            Navigation(
                start = "Home",
                type = NavigationType.DRAWER,
                tabs = listOf(
                    com.magec.dsl.model.TabConfig(label = "Inicio", icon = "home", route = "Home"),
                    com.magec.dsl.model.TabConfig(label = "Notas", icon = "list", route = "Notes"),
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val nav = file("com/example/app/generated/nav/NavGraph.kt")

        assertTrue(nav.contains("ModalNavigationDrawer("), "drawer missing — got:\n$nav")
        assertTrue(nav.contains("ModalDrawerSheet {"), "drawer sheet missing")
        assertTrue(nav.contains("NavigationDrawerItem("), "drawer items missing")
        assertTrue(nav.contains("rememberDrawerState(DrawerValue.Closed)"), "drawer state missing")
        assertTrue(nav.contains("import kotlinx.coroutines.launch"), "drawer close needs launch — got:\n$nav")
        assertTrue(nav.contains("startDestination = \"Home\""), "start destination missing")
    }

    @Test
    fun `dashboard viewmodel gets one repository per entity`() {
        val spec = spec(
            mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(type = WidgetType.STAT, entity = "Task", label = "Tareas"),
                        Widget(type = WidgetType.STAT, entity = "Note", label = "Notas"),
                    ),
                )
            ),
            navigation = null,
        )
        AppGenerator().generate(spec, tempDir)
        val module = file("com/example/app/generated/di/AppModule.kt")

        assertTrue(
            module.contains("get<TaskRepository>()"),
            "Task repo missing in dashboard DI — got:\n$module",
        )
        assertTrue(
            module.contains("get<NoteRepository>()"),
            "Note repo missing in dashboard DI — got:\n$module",
        )
    }

    @Test
    fun `route param not named id drives loadItem`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
            ),
            navigation = Navigation(
                start = "TaskDetail",
                type = NavigationType.STACK,
                routes = mapOf(
                    "TaskDetail" to RouteConfig(
                        screen = "TaskDetail",
                        params = mapOf("slug" to "string"),
                    )
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val navGraph = file("com/example/app/generated/nav/NavGraph.kt")

        assertTrue(
            navGraph.contains("val slug = backStackEntry.arguments?.getString(\"slug\")"),
            "param binding missing — got:\n$navGraph",
        )
        assertTrue(
            navGraph.contains("LaunchedEffect(slug) { viewModel.loadItem(slug) }"),
            "loadItem must use the declared param — got:\n$navGraph",
        )
        assertFalse(
            navGraph.contains("LaunchedEffect(id)"),
            "hardcoded 'id' must be gone — got:\n$navGraph",
        )
    }

    @Test
    fun `form route with id keeps a plain create route and loads for edit`() {
        // Regression (toolcheck on device, 2026-12-12): when omitting the
        // plain registration of every parameterized screen, a form with a route
        // /{id} stopped being the creation-FAB target; the CRUD pattern
        // standard (create from the list, edit from the detail) could not
        // expressible. The form must register twice: without id (create) and
        // with id (loadForEdit).
        val spec = spec(
            mapOf(
                "TaskList" to Screen(type = ScreenType.LIST, entity = "Task"),
                "TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
                "TaskForm" to Screen(type = ScreenType.FORM, entity = "Task"),
            ),
            navigation = Navigation(
                start = "TaskList",
                type = NavigationType.STACK,
                routes = mapOf(
                    "TaskDetail" to RouteConfig(screen = "TaskDetail", params = mapOf("id" to "string")),
                    "TaskForm" to RouteConfig(screen = "TaskForm", params = mapOf("id" to "string")),
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val navGraph = file("com/example/app/generated/nav/NavGraph.kt")

        assertTrue(
            navGraph.contains("composable(\"TaskForm\") {"),
            "plain create route for the form is missing — got:\n$navGraph",
        )
        assertTrue(
            navGraph.contains("composable(route = \"TaskForm/{id}\") { backStackEntry ->"),
            "parameterized edit route is missing — got:\n$navGraph",
        )
        assertTrue(
            navGraph.contains("LaunchedEffect(id) { viewModel.loadForEdit(id) }"),
            "edit route must load the record — got:\n$navGraph",
        )
        assertFalse(
            navGraph.contains("composable(\"TaskDetail\") {"),
            "detail must not get a plain registration — got:\n$navGraph",
        )
    }

    @Test
    fun `detail viewmodel gets one repository per rendered relation`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Project" to Entity(fields = mapOf("name" to Field(type = FieldType.TEXT, required = true))),
                "Task" to Entity(
                    fields = mapOf(
                        "title" to Field(type = FieldType.TEXT, required = true),
                        "project" to Field(type = FieldType.RELATION, relationTo = "Project", optional = true),
                        "tags" to Field(type = FieldType.RELATION_LIST, relationTo = "Project", required = true),
                    )
                ),
            ),
            screens = mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    fields = listOf(
                        com.magec.dsl.model.FieldRef.Field("title"),
                        com.magec.dsl.model.FieldRef.Field("project"),
                        com.magec.dsl.model.FieldRef.Field("tags"),
                    ),
                ),
            ),
            navigation = null,
        )
        AppGenerator().generate(spec, tempDir)
        val module = file("com/example/app/generated/di/AppModule.kt")

        assertTrue(
            module.contains("TaskDetailViewModel(get(), get<ProjectRepository>(), get<ProjectRepository>())"),
            "detail DI must inject the relation repositories — got:\n$module",
        )
    }

    @Test
    fun `route deepLinks become navDeepLink patterns`() {
        val spec = spec(
            mapOf(
                "TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
            ),
            navigation = Navigation(
                start = "TaskDetail",
                type = NavigationType.STACK,
                routes = mapOf(
                    "TaskDetail" to RouteConfig(
                        screen = "TaskDetail",
                        params = mapOf("id" to "string"),
                        deepLinks = listOf("tasks/{id}"),
                    )
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val navGraph = file("com/example/app/generated/nav/NavGraph.kt")

        assertTrue(
            navGraph.contains("deepLinks = listOf(navDeepLink { uriPattern = \"magec://com.example.app/tasks/{id}\" })"),
            "navDeepLink missing — got:\n$navGraph",
        )
    }

    @Test
    fun `wizard with a parameterized route registers the creation target too`() {
        // Device sweep of the reading-log trial specification (2026-12-13) found a
        // crash: the list FAB navigates to "BookForm" while only "BookForm/{id}"
        // was registered, because the record-less target was emitted for FORM but
        // not for WIZARD. Both patterns must exist, and the parameterized wizard
        // must load the record it was given (wizards emit the same loadForEdit).
        val spec = spec(
            mapOf(
                "BookList" to Screen(
                    type = ScreenType.LIST,
                    entity = "Task",
                    actions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.NAVIGATE,
                            route = "BookForm",
                            icon = "add",
                        )
                    ),
                ),
                "BookForm" to Screen(type = ScreenType.WIZARD, entity = "Task"),
                "BookDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
            ),
            Navigation(
                start = "BookList",
                type = NavigationType.STACK,
                routes = mapOf(
                    "BookForm" to RouteConfig(screen = "BookForm", params = mapOf("id" to "string")),
                    "BookDetail" to RouteConfig(screen = "BookDetail", params = mapOf("id" to "string")),
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val navGraph = file("com/example/app/generated/nav/NavGraph.kt")

        assertTrue(
            Regex("""composable\("BookForm"\)""").containsMatchIn(navGraph),
            "wizard creation route missing — the FAB navigation would crash — got:\n$navGraph",
        )
        assertTrue(
            navGraph.contains("composable(route = \"BookForm/{id}\""),
            "wizard edit route missing — got:\n$navGraph",
        )
        assertTrue(
            navGraph.contains("viewModel.loadForEdit(id)"),
            "parameterized wizard does not load the record for editing — got:\n$navGraph",
        )
        // Detail legitimately requires its id: no bare destination for it.
        assertFalse(
            Regex("""composable\("BookDetail"\)""").containsMatchIn(navGraph),
            "detail must not be registered without its id — got:\n$navGraph",
        )
    }
}
