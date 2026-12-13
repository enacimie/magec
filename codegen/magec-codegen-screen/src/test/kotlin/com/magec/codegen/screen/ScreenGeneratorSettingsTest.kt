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
 * Settings with a real `default` (DSL-8): previously it was ignored and the setting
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

    @Test
    fun `numeric setting with min max validates on input and gates the write`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            screens = mapOf("AppSettings" to Screen(type = ScreenType.SETTINGS)),
            settings = mapOf(
                "volume" to Setting(type = SettingType.INT, default = "5", min = "0", max = "10"),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("AppSettingsScreen.kt")
        val viewModel = screenFile("AppSettingsViewModel.kt")

        // T10: min/max is no longer blocked: the codegen emits real validation.
        assertTrue(
            screen.contains("var volumeRange by remember { mutableStateOf<String?>(null) }"),
            "range error state must exist — got:\n$screen",
        )
        assertTrue(
            screen.contains("parsed.toDouble() > 10.0") && screen.contains("parsed.toDouble() < 0.0"),
            "bounds must be compared — got:\n$screen",
        )
        assertTrue(
            screen.contains("if (volumeRange == null) viewModel.setVolume(input.toIntOrNull() ?: 0)"),
            "write must be gated by validity — got:\n$screen",
        )
        assertTrue(
            screen.contains("KeyboardOptions(keyboardType = KeyboardType.Number)"),
            "numeric keyboard missing — got:\n$screen",
        )
        // El default sigue llegando al DataStore.
        assertTrue(viewModel.contains("getInt(\"volume\", 5)"), "default missing — got:\n$viewModel")
    }

    @Test
    fun `decimal and currency settings get their keyboard type`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            screens = mapOf("AppSettings" to Screen(type = ScreenType.SETTINGS)),
            settings = mapOf(
                "ratio" to Setting(type = SettingType.DECIMAL, default = "1.5"),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("AppSettingsScreen.kt")
        assertTrue(
            screen.contains("KeyboardOptions(keyboardType = KeyboardType.Decimal)"),
            "decimal keyboard missing — got:\n$screen",
        )
    }

    @Test
    fun `date and time settings get real Material 3 pickers persisting ISO strings`() {
        val spec = AppSpec(
            app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
            screens = mapOf("AppSettings" to Screen(type = ScreenType.SETTINGS)),
            settings = mapOf(
                "cumple" to Setting(type = SettingType.DATE, default = "2000-01-01"),
                "alarma" to Setting(type = SettingType.TIME, default = "08:30"),
            ),
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("AppSettingsScreen.kt")
        val viewModel = screenFile("AppSettingsViewModel.kt")

        // T17: real DatePickerDialog and TimePicker, not free text.
        assertTrue(screen.contains("DatePickerDialog("), "date picker missing — got:\n$screen")
        assertTrue(screen.contains("TimePicker(state = alarmaTimeState)"), "time picker missing — got:\n$screen")
        assertTrue(
            screen.contains("viewModel.setCumple(java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString())"),
            "date confirm must persist ISO — got:\n$screen",
        )
        assertTrue(
            screen.contains("viewModel.setAlarma(\"%02d:%02d\".format(alarmaTimeState.hour, alarmaTimeState.minute))"),
            "time confirm must persist HH:mm — got:\n$screen",
        )
        // The default reaches the DataStore (canonical String).
        assertTrue(
            viewModel.contains("getString(\"cumple\", \"2000-01-01\")") && viewModel.contains("getString(\"alarma\", \"08:30\")"),
            "defaults must round-trip as strings — got:\n$viewModel",
        )
    }
}
