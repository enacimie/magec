package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.PluginRef
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Las pantallas `type: plugin` no generan UiState/ViewModel/composable: su
 * render lives in the plugin and the NavGraph uses PluginScreenRoute.
 */
class ScreenGeneratorPluginScreenTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        plugins = listOf(PluginRef(id = "sensors", version = "1.0.0")),
        entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT)))),
        screens = screens,
    )

    @Test
    fun `plugin screen generates no files`() {
        val generated = ScreenGenerator().generate(
            spec(mapOf("Sensores" to Screen(type = ScreenType.PLUGIN, plugin = "sensors", screen = "live"))),
            tempDir,
        )
        assertTrue(generated.isEmpty(), "expected no generated files, got: $generated")
        assertFalse(tempDir.resolve("com/example/app/generated/screen/SensoresScreen.kt").toFile().exists())
        assertFalse(tempDir.resolve("com/example/app/generated/screen/SensoresViewModel.kt").toFile().exists())
        assertFalse(tempDir.resolve("com/example/app/generated/screen/SensoresUiState.kt").toFile().exists())
    }

    @Test
    fun `regular screens still generate`() {
        val generated = ScreenGenerator().generate(
            spec(mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task"))),
            tempDir,
        )
        assertTrue(generated.isNotEmpty())
        assertTrue(tempDir.resolve("com/example/app/generated/screen/HomeScreen.kt").toFile().exists())
    }

    @Test
    fun `plugin screen generates no kotlin sources even amid normal screens`() {
        val generated = ScreenGenerator().generate(
            spec(
                mapOf(
                    "Home" to Screen(type = ScreenType.LIST, entity = "Task"),
                    "Dibujo" to Screen(type = ScreenType.PLUGIN, plugin = "canvas", screen = "draw"),
                )
            ),
            tempDir,
        )
        assertEquals(3, generated.size, "list screen generates UiState + ViewModel + Screen only")
        assertFalse(generated.any { it.fileName.toString().startsWith("Dibujo") })
    }
}
