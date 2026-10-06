package com.magec.cli

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

class CodegenPipelineIntegrationTest {

    @TempDir
    lateinit var tempDir: Path

    private lateinit var projectDir: File

    @BeforeEach
    fun setup() {
        projectDir = tempDir.toFile()
    }

    private fun copyExpensesFixture() {
        // Resolve from the repo root, independent of the test's CWD
        // (Gradle test CWD is the module dir; IDE runs may differ).
        val repoRoot = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: throw IllegalStateException("Repo root not found from ${System.getProperty("user.dir")}")
        val fixture = File(repoRoot, "examples/expenses/app.yaml")
        if (!fixture.exists()) {
            throw IllegalStateException("Fixture missing at ${fixture.absolutePath}")
        }
        fixture.copyTo(File(projectDir, "app.yaml"), overwrite = true)
    }

    @Test
    fun `pipeline succeeds for expenses example`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()

        assertTrue(result.success, "Pipeline failed: ${result.errors}")
        assertTrue(result.generatedFiles.isNotEmpty())
        assertTrue(result.spec != null)
        assertEquals("Expenses", result.spec!!.app.name)
    }

    @Test
    fun `generates gradle files`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val outputDir = result.outputDir!!
        assertTrue(Files.exists(outputDir.resolve("settings.gradle.kts")))
        assertTrue(Files.exists(outputDir.resolve("build.gradle.kts")))
        assertTrue(Files.exists(outputDir.resolve("gradle.properties")))
    }

    @Test
    fun `generates entity files`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val javaDir = result.outputDir!!.resolve("app/src/main/java/com/example/expenses/generated/entity")
        assertTrue(Files.exists(javaDir.resolve("Expense.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseDao.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseRepository.kt")))
        assertTrue(Files.exists(javaDir.resolve("Converters.kt")))
        assertTrue(Files.exists(javaDir.resolve("AppDatabase.kt")))
    }

    @Test
    fun `generates screen files for all screen types`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val javaDir = result.outputDir!!.resolve("app/src/main/java/com/example/expenses/generated/screen")
        assertTrue(Files.exists(javaDir.resolve("HomeUiState.kt")))
        assertTrue(Files.exists(javaDir.resolve("HomeViewModel.kt")))
        assertTrue(Files.exists(javaDir.resolve("HomeScreen.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseFormUiState.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseFormViewModel.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseFormScreen.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseDetailUiState.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseDetailViewModel.kt")))
        assertTrue(Files.exists(javaDir.resolve("ExpenseDetailScreen.kt")))
        assertTrue(Files.exists(javaDir.resolve("SummaryUiState.kt")))
        assertTrue(Files.exists(javaDir.resolve("SummaryViewModel.kt")))
        assertTrue(Files.exists(javaDir.resolve("SummaryScreen.kt")))
        assertTrue(Files.exists(javaDir.resolve("SettingsUiState.kt")))
        assertTrue(Files.exists(javaDir.resolve("SettingsViewModel.kt")))
        assertTrue(Files.exists(javaDir.resolve("SettingsScreen.kt")))
    }

    @Test
    fun `generates app infrastructure files`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val baseDir = result.outputDir!!.resolve("app/src/main/java/com/example/expenses/generated")
        assertTrue(Files.exists(baseDir.resolve("MagecApp.kt")))
        assertTrue(Files.exists(baseDir.resolve("MainActivity.kt")))
        assertTrue(Files.exists(baseDir.resolve("nav/NavGraph.kt")))
        assertTrue(Files.exists(baseDir.resolve("di/AppModule.kt")))
        assertTrue(Files.exists(baseDir.resolve("theme/Theme.kt")))
        assertTrue(Files.exists(baseDir.resolve("rules/Rules.kt")))
    }

    @Test
    fun `generates resources`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val resDir = result.outputDir!!.resolve("app/src/main/res")
        assertTrue(Files.exists(resDir.resolve("values/strings.xml")))
        assertTrue(Files.exists(resDir.resolve("values/colors.xml")))
        assertTrue(Files.exists(resDir.resolve("values/themes.xml")))
    }

    @Test
    fun `generates manifest with internet permission`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val manifest = result.outputDir!!.resolve("app/src/main/AndroidManifest.xml")
        assertTrue(Files.exists(manifest))
        val content = Files.readString(manifest)
        assertTrue(content.contains("android.permission.INTERNET"))
        assertTrue(content.contains("com.example.expenses.generated.MagecApp"))
        assertTrue(content.contains("com.example.expenses.generated.MainActivity"))
    }

    @Test
    fun `list screen contains LazyColumn and search`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val homeScreen = result.outputDir!!
            .resolve("app/src/main/java/com/example/expenses/generated/screen/HomeScreen.kt")
        val content = Files.readString(homeScreen)
        assertTrue(content.contains("LazyColumn"))
        assertTrue(content.contains("OutlinedTextField"))
        assertTrue(content.contains("FloatingActionButton"))
        assertTrue(content.contains("ListItem"))
    }

    @Test
    fun `form screen contains input fields`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val formScreen = result.outputDir!!
            .resolve("app/src/main/java/com/example/expenses/generated/screen/ExpenseFormScreen.kt")
        val content = Files.readString(formScreen)
        assertTrue(content.contains("OutlinedTextField"))
        assertTrue(content.contains("Button"))
        assertTrue(content.contains("R.string.common_save"))
    }

    @Test
    fun `settings screen contains sections`() {
        copyExpensesFixture()
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success)

        val settingsScreen = result.outputDir!!
            .resolve("app/src/main/java/com/example/expenses/generated/screen/SettingsScreen.kt")
        val content = Files.readString(settingsScreen)
        assertTrue(content.contains("R.string.screen_"))
        assertTrue(content.contains("HorizontalDivider"))
    }

    @Test
    fun `fails gracefully when app yaml missing`() {
        val result = CodegenPipeline(projectDir).execute()
        assertTrue(!result.success)
        assertTrue(result.errors.isNotEmpty())
    }

    @Test
    fun `pipeline is idempotent`() {
        copyExpensesFixture()
        val result1 = CodegenPipeline(projectDir).execute()
        assertTrue(result1.success)
        val count1 = result1.generatedFiles.size

        // Same spec -> incremental skip (no files regenerated).
        val result2 = CodegenPipeline(projectDir).execute()
        assertTrue(result2.success)
        assertTrue(result2.codegenSkipped)

        // Forced regeneration produces the same file set again.
        val result3 = CodegenPipeline(projectDir, forceRegenerate = true).execute()
        assertTrue(result3.success)
        assertEquals(count1, result3.generatedFiles.size)
    }

    @Test
    fun `second execute skips codegen when spec unchanged`() {
        copyExpensesFixture()
        val first = CodegenPipeline(projectDir).execute()
        assertTrue(first.success)
        assertFalse(first.codegenSkipped)
        assertTrue(first.generatedFiles.isNotEmpty())

        val second = CodegenPipeline(projectDir).execute()
        assertTrue(second.success)
        assertTrue(second.codegenSkipped, "unchanged spec must skip generation")
        assertTrue(second.generatedFiles.isEmpty())

        // Touching app.yaml invalidates the fingerprint.
        File(projectDir, "app.yaml").writeText(
            File(projectDir, "app.yaml").readText() + "\n# touched\n",
        )
        val third = CodegenPipeline(projectDir).execute()
        assertTrue(third.success)
        assertFalse(third.codegenSkipped)

        // Force flag bypasses the cache even without changes.
        val forced = CodegenPipeline(projectDir, forceRegenerate = true).execute()
        assertFalse(forced.codegenSkipped)
    }

    @Test
    fun `manifest declares plugin receivers only when the plugin is declared`() {
        copyExpensesFixture()
        val without = CodegenPipeline(projectDir).execute()
        assertTrue(without.success, "Pipeline failed: ${without.errors}")
        val cleanManifest = Files.readString(without.outputDir!!.resolve("app/src/main/AndroidManifest.xml"))
        assertFalse(cleanManifest.contains("AlarmReceiver"), "no plugin declared → no receivers")

        File(projectDir, "app.yaml").writeText(
            """
            schema: "1.0"
            app: {name: Alarmas, id: com.example.alarmas, version: "1.0.0", versionCode: 1}
            plugins:
              - {id: alarms, version: "1.0.0"}
            entities:
              Nota:
                fields:
                  title: {type: text, required: true}
            screens:
              Lista: {type: list, entity: Nota}
            navigation: {start: Lista, type: stack}
            """.trimIndent()
        )

        val withAlarms = CodegenPipeline(projectDir).execute()
        assertTrue(withAlarms.success, "Pipeline failed: ${withAlarms.errors}")
        val manifest = Files.readString(withAlarms.outputDir!!.resolve("app/src/main/AndroidManifest.xml"))

        // Componentes del manifiesto declarados por el plugin (en modo copia
        // los manifiestos de los módulos no se copian: la única fuente es el catálogo).
        assertTrue(manifest.contains("com.magec.runtime.plugins.alarms.AlarmReceiver"))
        assertTrue(manifest.contains("com.magec.runtime.plugins.alarms.BootReceiver"))
        assertTrue(manifest.contains("android.intent.action.BOOT_COMPLETED"))
        assertTrue(manifest.contains("com.magec.runtime.plugins.alarms.FIRE"))
        // Permisos del plugin.
        assertTrue(manifest.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(manifest.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
        assertTrue(manifest.contains("android.permission.SCHEDULE_EXACT_ALARM"))
    }

    @Test
    fun `use tokens declare camera and microphone permissions`() {
        copyExpensesFixture()
        val base = File(projectDir, "app.yaml").readText()
        File(projectDir, "app.yaml").writeText(
            base.replace("use:\n  - internet", "use:\n  - internet\n  - camera\n  - microphone")
        )

        val result = CodegenPipeline(projectDir).execute()
        assertTrue(result.success, "Pipeline failed: ${result.errors}")
        val manifest = Files.readString(result.outputDir!!.resolve("app/src/main/AndroidManifest.xml"))

        assertTrue(manifest.contains("android.permission.CAMERA"))
        assertTrue(manifest.contains("android.permission.RECORD_AUDIO"))
        assertTrue(manifest.contains("android.hardware.camera"), "camera use also declares the feature")
    }
}
