package com.magec.codegen.app

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Theme resources must exist for both configurations.
 *
 * Regression (capability sweep, 2026-12-14): `windowBackground` pointed at a single
 * static `@color/surface` and there was no `values-night`, so in the dark theme the
 * activity drew white behind the content. Core screens hid it with their Scaffold;
 * a capability screen without one showed the dark palette's text on a white window,
 * measured at 1.70:1.
 */
class ResourceGeneratorNightThemeTest {

    @TempDir
    lateinit var tempDir: Path

    private val spec = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT)))),
        screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task")),
    )

    private fun res(rel: String) = tempDir.resolve("app/src/main/res/$rel").toFile()

    @Test
    fun `night resources give the window the same dark surface as the runtime palette`() {
        ResourceGenerator().generate(spec, tempDir)

        val light = res("values/themes.xml")
        val nightTheme = res("values-night/themes.xml")
        val nightColors = res("values-night/colors.xml")

        assertTrue(light.exists() && light.readText().contains("android:Theme.Material.Light.NoActionBar"),
            "light theme must stay light — got:\n${light.readText()}")
        assertTrue(nightTheme.exists(), "values-night/themes.xml must be generated")
        assertTrue(nightTheme.readText().contains("android:Theme.Material.NoActionBar"),
            "the night theme must use the dark platform parent")
        assertTrue(nightTheme.readText().contains("android:windowBackground\">@color/surface"),
            "the night window background must follow the themed surface")

        assertTrue(nightColors.exists(), "values-night/colors.xml must be generated")
        val colors = nightColors.readText()
        // #1C1B1F / #E6E1E5 / #CAC4D0 are MagecTheme's dark values: the XML layer
        // and the Compose palette may not disagree about what "dark" means.
        for (expected in listOf("#1C1B1F", "#E6E1E5", "#CAC4D0")) {
            assertTrue(colors.contains(expected), "night colors need $expected — got:\n$colors")
        }
    }
}
