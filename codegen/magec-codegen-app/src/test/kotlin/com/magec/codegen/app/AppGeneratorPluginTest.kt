package com.magec.codegen.app

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.PluginRef
import com.magec.dsl.model.PluginSource
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Golden tests for factory plugin registration in MagecApp.kt.
 *
 * Covers the identifier-normalization fix: plugin ids with hyphens
 * ("social-auth") or mixed case must generate valid Kotlin package
 * segments, class names and config types.
 */
class AppGeneratorPluginTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(plugins: List<PluginRef>) = AppSpec(
        app = AppInfo(
            name = "Plugin App",
            id = "com.example.pluginapp",
            version = "1.0.0",
            versionCode = 1,
        ),
        screens = mapOf(
            "Home" to Screen(type = ScreenType.LIST, entity = null)
        ),
        plugins = plugins,
    )

    private fun generateMagecApp(spec: AppSpec): String {
        AppGenerator().generate(spec, tempDir)
        val appFile = tempDir.resolve("com/example/pluginapp/generated/MagecApp.kt")
        assertTrue(appFile.toFile().exists(), "MagecApp.kt should be generated")
        return appFile.toFile().readText()
    }

    @Test
    fun `plugin screen with params gets a parameterized route with defaults`() {
        val spec = AppSpec(
            app = AppInfo(
                name = "App",
                id = "com.example.app",
                version = "1.0.0",
                versionCode = 1,
            ),
            plugins = listOf(PluginRef(id = "webview-plus", version = "1.0.0")),
            screens = mapOf(
                "Home" to Screen(type = ScreenType.LIST, entity = null),
                "Navegador" to Screen(
                    type = ScreenType.PLUGIN,
                    plugin = "webview-plus",
                    screen = "browser",
                    params = mapOf("url" to "https://example.com/"),
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val nav = tempDir.resolve("com/example/app/generated/nav/NavGraph.kt").toFile().readText()

        assertTrue(
            nav.contains("\"Navegador?url={url}\""),
            "plugin screen must get a query-arg route — got:\n$nav",
        )
        assertTrue(
            nav.contains("navArgument(\"url\") { defaultValue = \"https://example.com/\" }"),
            "declared param must become the navArgument default — got:\n$nav",
        )
        assertTrue(nav.contains("params = pluginParams,"), "route args must reach PluginScreenRoute")
    }

    @Test
    fun `plugin screen route announces the screen change`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            plugins = listOf(PluginRef(id = "webview-plus", version = "1.0.0")),
            screens = mapOf(
                "Home" to Screen(type = ScreenType.LIST, entity = null),
                "Browser" to Screen(type = ScreenType.PLUGIN, plugin = "webview-plus", screen = "browser"),
            ),
            navigation = com.magec.dsl.model.Navigation(
                start = "Home",
                type = com.magec.dsl.model.NavigationType.STACK,
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val nav = tempDir.resolve("com/example/app/generated/nav/NavGraph.kt").toFile().readText()

        assertTrue(
            nav.contains(
                "LaunchedEffect(screen.route) { a11yView.announceForAccessibility(" +
                    "a11yContext.getString(R.string.a11y_screen_changed)) }",
            ),
            "dynamic plugin screen changes must be announced — got:\n$nav",
        )
        assertTrue(
            nav.contains("composable(\"Browser\")"),
            "static plugin screen route missing — got:\n$nav",
        )
        assertTrue(
            nav.contains(
                "LaunchedEffect(Unit) { a11yView.announceForAccessibility(" +
                    "a11yContext.getString(R.string.screen_browser_title)) }",
            ),
            "static plugin screen changes must be announced — got:\n$nav",
        )
    }

    @Test
    fun `hyphenated plugin id generates valid package and class`() {
        val out = generateMagecApp(
            spec(
                listOf(
                    PluginRef(id = "file-storage", version = "1.0.0", source = PluginSource.LOCAL)
                )
            )
        )

        assertTrue(
            out.contains("FileStoragePlugin()"),
            "file-storage must normalize to file_storage.FileStoragePlugin — got:\n$out"
        )
        assertTrue(out.contains("registry.registerPlugin(file_storage)"), "plugin must be registered")
        assertFalse(out.contains("file-storage.File"), "raw hyphenated id must not leak into code")
    }

    @Test
    fun `simple plugin id with config generates config call`() {
        val out = generateMagecApp(
            spec(
                listOf(
                    PluginRef(
                        id = "payments",
                        version = "1.0.0",
                        source = PluginSource.LOCAL,
                        config = mapOf("currency" to "USD", "environment" to "test"),
                    )
                )
            )
        )

        assertTrue(out.contains("PaymentsPlugin()"), "plugin class missing — got:\n$out")
        assertTrue(
            out.contains("payments.configure(mapOf("),
            "config must be applied via configure(mapOf(...)) — got:\n$out"
        )
        assertTrue(out.contains("\"currency\" to \"USD\""))
        assertTrue(out.contains("\"environment\" to \"test\""))
    }

    @Test
    fun `multiple plugins all registered`() {
        val out = generateMagecApp(
            spec(
                listOf(
                    PluginRef(id = "payments", version = "1.0.0", source = PluginSource.LOCAL),
                    PluginRef(id = "file-storage", version = "1.0.0", source = PluginSource.LOCAL),
                    PluginRef(id = "i18n", version = "1.0.0", source = PluginSource.LOCAL),
                    PluginRef(id = "theme", version = "1.0.0", source = PluginSource.LOCAL),
                )
            )
        )

        assertTrue(out.contains("PaymentsPlugin()"))
        assertTrue(out.contains("FileStoragePlugin()"))
        assertTrue(out.contains("I18nPlugin()"))
        assertTrue(out.contains("ThemePlugin()"))
        assertTrue(out.contains("registry.registerPlugin(payments)"))
        assertTrue(out.contains("registry.registerPlugin(file_storage)"))
        assertTrue(out.contains("registry.registerPlugin(i18n)"))
        assertTrue(out.contains("registry.registerPlugin(theme)"))
    }

    @Test
    fun `no plugins means no plugin code`() {
        val out = generateMagecApp(spec(emptyList()))

        assertTrue(out.contains("// No plugins configured"))
        assertFalse(out.contains("registerPlugin("))
    }

    @Test
    fun `teardown is wired on destroy when plugins are declared`() {
        AppGenerator().generate(
            spec(listOf(PluginRef(id = "tts", version = "1.0.0", source = PluginSource.LOCAL))),
            tempDir,
        )
        val out = tempDir.resolve("com/example/pluginapp/generated/MainActivity.kt").toFile().readText()

        assertTrue(out.contains("override fun onDestroy"), "onDestroy missing — got:\n$out")
        assertTrue(out.contains("if (isFinishing)"), "rotation must not tear plugins down — got:\n$out")
        assertTrue(
            out.contains("get<PluginRegistry>()"),
            "registry lookup missing — got:\n$out",
        )
        assertTrue(out.contains(".teardown()"), "teardown call missing — got:\n$out")
    }

    @Test
    fun `no teardown wiring without plugins or miniapps`() {
        AppGenerator().generate(spec(emptyList()), tempDir)
        val out = tempDir.resolve("com/example/pluginapp/generated/MainActivity.kt").toFile().readText()

        assertFalse(out.contains("onDestroy"), "no plugins → no lifecycle code — got:\n$out")
        assertFalse(out.contains("teardown"), "no plugins → no teardown reference — got:\n$out")
    }

    @Test
    fun `declaring theme wires the runtime controller into AppTheme`() {
        AppGenerator().generate(
            spec(listOf(PluginRef(id = "theme", version = "1.0.0"))),
            tempDir,
        )
        val themeFile = tempDir.resolve("com/example/pluginapp/generated/theme/Theme.kt")
        assertTrue(themeFile.toFile().exists(), "Theme.kt should be generated")
        val out = themeFile.toFile().readText()

        assertTrue(
            out.contains("ThemeManager.isDark("),
            "AppTheme must resolve the runtime preference — got:\n$out"
        )
        assertFalse(
            out.contains("single { com.magec.runtime.theme.ThemeManager() }"),
            "ThemeManager is an object; no DI registration needed",
        )
    }

    @Test
    fun `without the theme plugin AppTheme keeps the static default`() {
        AppGenerator().generate(spec(emptyList()), tempDir)
        val themeFile = tempDir.resolve("com/example/pluginapp/generated/theme/Theme.kt")
        val out = themeFile.toFile().readText()

        assertFalse(
            out.contains("ThemeManager.isDark("),
            "no theme plugin → generated theme must not carry plugin code — got:\n$out"
        )
    }

    @Test
    fun `miniapp runtime services are registered in DI when miniapps capability is declared`() {
        AppGenerator().generate(
            spec(listOf(PluginRef(id = "miniapps", version = "1.0.0", source = PluginSource.LOCAL))),
            tempDir,
        )
        val out = tempDir.resolve("com/example/pluginapp/generated/di/AppModule.kt").toFile().readText()

        assertTrue(out.contains("MiniAppRegistry("), "MiniAppRegistry DI missing")
        assertTrue(out.contains("FileMiniAppStorage("), "FileMiniAppStorage DI missing")
        assertTrue(out.contains("miniapps/registry.json"), "registry path missing")
        assertTrue(out.contains("MiniAppInterpreter("), "MiniAppInterpreter DI missing")
        assertTrue(out.contains("MiniAppDataStore("), "MiniAppDataStore DI missing")
        assertTrue(out.contains("MiniAppScreenController("), "MiniAppScreenController DI missing")
    }

    @Test
    fun `miniapp runtime is absent when capability is not declared`() {
        AppGenerator().generate(spec(emptyList()), tempDir)
        val di = tempDir.resolve("com/example/pluginapp/generated/di/AppModule.kt").toFile().readText()
        val nav = tempDir.resolve("com/example/pluginapp/generated/nav/NavGraph.kt").toFile().readText()

        assertFalse(di.contains("miniapp"), "miniapp DI must not leak without the capability — got:\n$di")
        assertFalse(nav.contains("miniapp"), "miniapp routes must not leak without the capability — got:\n$nav")
    }

    @Test
    fun `navgraph registers miniapp routes dynamically when capability is declared`() {
        AppGenerator().generate(
            spec(listOf(PluginRef(id = "miniapps", version = "1.0.0", source = PluginSource.LOCAL))),
            tempDir,
        )
        val out = tempDir.resolve("com/example/pluginapp/generated/nav/NavGraph.kt").toFile().readText()

        assertTrue(
            out.contains("miniAppRegistry.getRoutes().forEach { route ->"),
            "dynamic mini-app route registration missing — got:\n$out"
        )
        assertTrue(out.contains("MiniAppScreenHost("), "MiniAppScreenHost call missing")
        assertTrue(out.contains("screenId = route.screenId,"))
        assertTrue(out.contains("controller = miniAppController,"))
    }

    @Test
    fun `capability-only app does not register plugin classes`() {
        val out = generateMagecApp(
            spec(listOf(PluginRef(id = "miniapps", version = "1.0.0", source = PluginSource.LOCAL)))
        )

        assertTrue(out.contains("// No plugins configured"))
        assertFalse(out.contains("registerPlugin("))
    }

    // ─── Pantallas type: plugin (F7) ─────────────────────────────────────

    @Test
    fun `plugin screen destination renders via PluginScreenRoute`() {
        val spec = AppSpec(
            app = AppInfo(name = "Plugin App", id = "com.example.pluginapp", version = "1.0.0", versionCode = 1),
            plugins = listOf(PluginRef(id = "sensors", version = "1.0.0", source = PluginSource.LOCAL)),
            screens = mapOf(
                "Sensores" to Screen(
                    type = ScreenType.PLUGIN,
                    plugin = "sensors",
                    screen = "live",
                    params = mapOf("mode" to "full"),
                ),
            ),
            navigation = com.magec.dsl.model.Navigation(
                start = "Sensores",
                type = com.magec.dsl.model.NavigationType.STACK,
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val nav = tempDir.resolve("com/example/pluginapp/generated/nav/NavGraph.kt").toFile().readText()

        assertTrue(nav.contains("PluginScreenRoute("), "PluginScreenRoute missing — got:\n$nav")
        assertTrue(nav.contains("pluginId = \"sensors\""))
        assertTrue(nav.contains("screenId = \"live\""))
        assertTrue(nav.contains("params = pluginParams,"), "declared params must be passed through — got:\n$nav")
        assertTrue(
            nav.contains("navArgument(\"mode\") { defaultValue = \"full\" }"),
            "declared param must become the navArgument default — got:\n$nav",
        )
        assertFalse(nav.contains("SensoresViewModel"), "plugin screens have no generated ViewModel")
        assertFalse(nav.contains("SensoresScreen("), "plugin screens have no generated composable")
    }

    @Test
    fun `plugin screen works as a bottom tab destination`() {
        val spec = AppSpec(
            app = AppInfo(name = "Plugin App", id = "com.example.pluginapp", version = "1.0.0", versionCode = 1),
            plugins = listOf(PluginRef(id = "canvas", version = "1.0.0", source = PluginSource.LOCAL)),
            screens = mapOf(
                "Home" to Screen(type = ScreenType.LIST, entity = null),
                "Dibujo" to Screen(type = ScreenType.PLUGIN, plugin = "canvas", screen = "draw"),
            ),
            navigation = com.magec.dsl.model.Navigation(
                start = "Home",
                type = com.magec.dsl.model.NavigationType.BOTTOM_TABS,
                tabs = listOf(
                    com.magec.dsl.model.TabConfig(label = "Inicio", icon = "home", route = "Home"),
                    com.magec.dsl.model.TabConfig(label = "Dibujo", icon = "edit", route = "Dibujo"),
                ),
            ),
        )
        AppGenerator().generate(spec, tempDir)
        val nav = tempDir.resolve("com/example/pluginapp/generated/nav/NavGraph.kt").toFile().readText()

        assertTrue(nav.contains("composable(\"Dibujo\")"))
        assertTrue(nav.contains("pluginId = \"canvas\""))
        assertTrue(nav.contains("screenId = \"draw\""))
        assertFalse(nav.contains("DibujoViewModel"))
    }

    // ─── F6: secretos ────────────────────────────────────────────────────

    @Test
    fun `secrets are injected as generated constants and referenced in config`() {
        val spec = AppSpec(
            app = AppInfo(name = "Plugin App", id = "com.example.pluginapp", version = "1.0.0", versionCode = 1),
            secrets = listOf("OPENAI_API_KEY"),
            plugins = listOf(
                PluginRef(
                    id = "tts",
                    version = "1.0.0",
                    source = PluginSource.LOCAL,
                    config = mapOf("apiKey" to "secret.OPENAI_API_KEY", "language" to "es-ES"),
                )
            ),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = null)),
        )
        AppGenerator(secrets = mapOf("OPENAI_API_KEY" to "sk-test-123")).generate(spec, tempDir)

        val secretsFile = tempDir.resolve("com/example/pluginapp/generated/Secrets.kt").toFile()
        assertTrue(secretsFile.exists(), "Secrets.kt should be generated")
        val secretsText = secretsFile.readText()
        assertTrue(
            secretsText.contains("const val OPENAI_API_KEY: String = \"sk-test-123\""),
            "secret constant missing — got:\n$secretsText"
        )

        val app = tempDir.resolve("com/example/pluginapp/generated/MagecApp.kt").toFile().readText()
        assertTrue(
            app.contains("com.example.pluginapp.generated.Secrets.OPENAI_API_KEY"),
            "config must reference the generated secret — got:\n$app"
        )
        assertTrue(app.contains("\"language\" to \"es-ES\""), "plain config values stay literals")
        assertFalse(app.contains("sk-test-123"), "secret value must not appear in MagecApp.kt")
    }

    @Test
    fun `no secrets file when nothing is declared`() {
        AppGenerator().generate(spec(emptyList()), tempDir)
        assertFalse(
            tempDir.resolve("com/example/pluginapp/generated/Secrets.kt").toFile().exists(),
            "Secrets.kt must not exist without declared secrets"
        )
    }
}
