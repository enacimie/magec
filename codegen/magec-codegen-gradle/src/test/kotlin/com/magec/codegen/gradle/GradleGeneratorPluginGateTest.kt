package com.magec.codegen.gradle

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.PluginRef
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Compile by need: the generated project declares as dependencies only
 * dependency only the plugin modules present in `app.yaml`. A plugin that is not
 * declared is neither downloaded nor compiled.
 */
class GradleGeneratorPluginGateTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(plugins: List<PluginRef>) = AppSpec(
        app = AppInfo(
            name = "Gate App",
            id = "com.example.gateapp",
            version = "1.0.0",
            versionCode = 1,
        ),
        plugins = plugins,
    )

    private fun appBuild(plugins: List<PluginRef>, useArtifact: Boolean): String {
        GradleGenerator(useRuntimeArtifact = useArtifact).generate(spec(plugins), tempDir)
        return tempDir.resolve("app/build.gradle.kts").toFile().readText()
    }

    @Test
    fun `artifact mode declares only used plugin artifacts`() {
        val out = appBuild(
            listOf(
                PluginRef(id = "payments", version = "1.0.0"),
                PluginRef(id = "miniapps", version = "1.0.0"),
            ),
            useArtifact = true,
        )

        assertTrue(out.contains("com.magec:magec-runtime-android:0.3.0"), "core runtime missing — got:\n$out")
        assertTrue(out.contains("com.magec:magec-plugin-payments:0.3.0"), "payments artifact missing")
        assertTrue(out.contains("com.magec:magec-miniapp-android:0.3.0"), "miniapps artifact missing")
    }

    @Test
    fun `artifact mode omits unused plugins entirely`() {
        val out = appBuild(listOf(PluginRef(id = "payments", version = "1.0.0")), useArtifact = true)

        assertFalse(out.contains("magec-plugin-analytics"), "unused analytics must not be declared")
        assertFalse(out.contains("magec-plugin-maps"), "unused maps must not be declared")
        assertFalse(out.contains("magec-miniapp-android"), "unused miniapps must not be declared")
    }

    @Test
    fun `app without plugins declares no feature artifacts`() {
        val out = appBuild(emptyList(), useArtifact = true)

        assertTrue(out.contains("com.magec:magec-runtime-android:0.3.0"))
        assertFalse(out.contains("magec-plugin-"), "no plugin artifacts expected — got:\n$out")
        assertFalse(out.contains("magec-miniapp-android"), "miniapps artifact must not be declared")
    }

    @Test
    fun `copy mode keeps single runtime project and no artifacts`() {
        val out = appBuild(
            listOf(PluginRef(id = "payments", version = "1.0.0"), PluginRef(id = "miniapps", version = "1.0.0")),
            useArtifact = false,
        )

        assertTrue(out.contains("implementation(project(\":magec-runtime\"))"))
        assertFalse(out.contains("com.magec:magec-plugin-payments"), "copy mode must not pull artifacts")
        assertFalse(out.contains("com.magec:magec-miniapp-android"), "copy mode must not pull artifacts")
    }

    @Test
    fun `copy mode runtime module can compile plugin and miniapp sources`() {
        GradleGenerator(useRuntimeArtifact = false).generate(
            spec(
                listOf(
                    PluginRef(id = "payments", version = "1.0.0"),
                    PluginRef(id = "miniapps", version = "1.0.0"),
                )
            ),
            tempDir,
        )
        val runtimeBuild = tempDir.resolve("magec-runtime/build.gradle.kts").toFile().readText()

        assertTrue(runtimeBuild.contains("libs.compose.navigation"), "plugins use NavController — navigation dep required")
        assertTrue(runtimeBuild.contains("libs.kaml"), "miniapp interpreter requires kaml")
    }
}
