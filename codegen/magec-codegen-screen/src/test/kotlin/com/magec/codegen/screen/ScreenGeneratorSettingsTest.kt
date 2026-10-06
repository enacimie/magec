package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.Setting
import com.magec.dsl.model.SettingType
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Settings con `default` real (DSL-8): antes se ignoraba y el ajuste
 * arrancaba en ""/false/0.
 */
class ScreenGeneratorSettingsTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec() = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        screens = mapOf(
            "AppSettings" to Screen(type = ScreenType.SETTINGS),
        ),
        settings = mapOf(
            "theme" to Setting(type = SettingType.TEXT, default = "dark"),
            "fontSize" to Setting(type = SettingType.INT, default = "14"),
            "sync" to Setting(type = SettingType.BOOLEAN, default = "true"),
        ),
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `settings defaults reach the datastore and the initial state`() {
        ScreenGenerator().generate(spec(), tempDir)
        val viewModel = screenFile("AppSettingsViewModel.kt")
        val uiState = screenFile("AppSettingsUiState.kt")

        assertTrue(
            viewModel.contains("getString(\"theme\", \"dark\")"),
            "string default must reach the DataStore — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("getInt(\"fontSize\", 14)"),
            "int default must reach the DataStore — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("getBoolean(\"sync\", true)"),
            "boolean default must reach the DataStore — got:\n$viewModel",
        )
        assertTrue(uiState.contains("theme: String = \"dark\""), "UiState default missing — got:\n$uiState")
        assertTrue(uiState.contains("fontSize: Int = 14"), "UiState default missing — got:\n$uiState")
        assertTrue(uiState.contains("sync: Boolean = true"), "UiState default missing — got:\n$uiState")
    }
}
