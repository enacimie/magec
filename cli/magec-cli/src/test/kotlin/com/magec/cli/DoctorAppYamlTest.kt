package com.magec.cli

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * `magec doctor` validates app.yaml with the real parser (not just existence),
 * so it fails exactly when `build` would. These tests pin that contract.
 */
class DoctorAppYamlTest {

    @TempDir
    lateinit var tempDir: Path

    private fun repoRoot(): File =
        generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: throw IllegalStateException("Repo root not found from ${System.getProperty("user.dir")}")

    @Test
    fun `missing app yaml points at init`() {
        val (ok, detail) = checkAppYaml(File(tempDir.toFile(), "app.yaml"))
        assertFalse(ok)
        assertTrue(detail.contains("magec init"), "got: $detail")
    }

    @Test
    fun `valid example passes`() {
        val fixture = File(repoRoot(), "examples/expenses/app.yaml")
        val (ok, detail) = checkAppYaml(fixture)
        assertTrue(ok, "expected valid, got: $detail")
        assertEquals("valid", detail)
    }

    @Test
    fun `semantic errors are reported`() {
        val broken = File(tempDir.toFile(), "app.yaml")
        broken.writeText(
            """
            schema: "1.0"
            app:
              name: Broken
              id: com.example.broken
              version: "1.0.0"
              versionCode: 1
            entities: {}
            screens:
              Home:
                type: list
                entity: Missing
            navigation:
              start: Home
              type: stack
            """.trimIndent()
        )
        val (ok, detail) = checkAppYaml(broken)
        assertFalse(ok)
        assertTrue(detail.contains("issue(s)"), "got: $detail")
        assertTrue(detail.contains("Missing"), "got: $detail")
    }

    @Test
    fun `malformed yaml is a parse error`() {
        val broken = File(tempDir.toFile(), "app.yaml")
        broken.writeText("schema: \"1.0\"\napp: [not, a, map\n")
        val (ok, detail) = checkAppYaml(broken)
        assertFalse(ok)
        assertTrue(detail.contains("parse error"), "got: $detail")
    }
}
