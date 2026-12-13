package com.magec.codegen.gradle

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * compileSdk decoupling. A spec may target a lower API than the one the
 * bundled androidx needs; the generated project must compile against the
 * higher of the two, never against the lower target (androidx.core 1.15.0
 * fails at checkDebugAarMetadata when compileSdk is below 35).
 */
class GradleGeneratorCompileSdkTest {

    @TempDir
    lateinit var tempDir: Path

    private fun appBuild(targetSdk: String): String {
        val spec = AppSpec(
            app = AppInfo(
                name = "Sdk App",
                id = "com.example.sdkapp",
                version = "1.0.0",
                versionCode = 1,
                targetSdk = targetSdk,
            ),
        )
        GradleGenerator().generate(spec, tempDir)
        return tempDir.resolve("app/build.gradle.kts").toFile().readText()
    }

    @Test
    fun `a target below the androidx floor still compiles at the floor`() {
        val out = appBuild("34")
        assertTrue(out.contains("compileSdk = 35"), "compileSdk must reach the androidx floor - got:\n$out")
        assertTrue(out.contains("targetSdk = 34"), "the declared target must be honoured - got:\n$out")
    }

    @Test
    fun `a target above the floor compiles at the target`() {
        val out = appBuild("36")
        assertTrue(out.contains("compileSdk = 36"), "a higher target must win - got:\n$out")
        assertTrue(out.contains("targetSdk = 36"), "got:\n$out")
    }

    @Test
    fun `latest compiles at the floor`() {
        val out = appBuild("latest")
        assertTrue(out.contains("compileSdk = 35"), "latest must resolve to 35 - got:\n$out")
    }
}
