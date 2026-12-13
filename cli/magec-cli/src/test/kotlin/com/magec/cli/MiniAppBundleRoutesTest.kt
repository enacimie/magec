package com.magec.cli

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Bundled mini-app routes as valid navigation destinations (T20):
 * the pipeline reads the zips in `assets/miniapps/` and the validator accepts
 * `<id>/<screen>` in `navigate`/tabs only when the capability is declared
 * and the zip exists. Without a zip (or an unreadable one), the target is still an error.
 */
class MiniAppBundleRoutesTest {

    @TempDir
    lateinit var tempDir: Path

    private val appYaml = """
        schema: "1.0"
        app: {name: MAW, id: com.example.maw, version: "1.0.0", versionCode: 1}
        plugins:
          - {id: miniapps, version: "1.0.0"}
        entities:
          Task: {fields: {title: {type: text, required: true}}}
        screens:
          Home:
            type: list
            entity: Task
            actions:
              - {type: navigate, label: Abrir mini-app, route: com.example.wiz/alta}
        navigation:
          start: Home
          type: bottomTabs
          tabs:
            - {label: Home, icon: home, route: Home}
            - {label: Wiz, icon: add, route: com.example.wiz/alta}
    """.trimIndent()

    /** Writes a mini-app zip: with or without `screens` in the manifest. */
    private fun writeMiniAppZip(name: String, manifest: String, screenFiles: List<String>) {
        val assets = File(tempDir.toFile(), "assets/miniapps").apply { mkdirs() }
        ZipOutputStream(FileOutputStream(File(assets, name))).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest.toByteArray())
            zip.closeEntry()
            for (screen in screenFiles) {
                zip.putNextEntry(ZipEntry("screens/$screen.yaml"))
                zip.write("type: form\nentity: items\nfields: [$screen]\n".toByteArray())
                zip.closeEntry()
            }
        }
    }

    private fun writeApp() = File(tempDir.toFile(), "app.yaml").writeText(appYaml)

    @Test
    fun `bundled mini-app screens are navigable when declared in the manifest`() {
        writeApp()
        writeMiniAppZip(
            "wiz.zip",
            """{"id": "com.example.wiz", "name": "W", "version": "1.0.0", "uses": [], "screens": ["alta"]}""",
            screenFiles = listOf("alta"),
        )
        val result = CodegenPipeline(tempDir.toFile()).execute()
        assertTrue(
            result.success,
            "mini-app route must validate when its zip declares it — got: ${result.errors}",
        )
    }

    @Test
    fun `screens fall back to the yaml files when the manifest omits them`() {
        writeApp()
        writeMiniAppZip(
            "wiz.zip",
            """{"id": "com.example.wiz", "name": "W", "version": "1.0.0", "uses": []}""",
            screenFiles = listOf("alta"),
        )
        val result = CodegenPipeline(tempDir.toFile()).execute()
        assertTrue(
            result.success,
            "manifest-less screens must be discovered from screens/*.yaml — got: ${result.errors}",
        )
    }

    @Test
    fun `route stays rejected when no bundled zip declares it`() {
        writeApp()
        val result = CodegenPipeline(tempDir.toFile()).execute()
        assertFalseSuccess(result)
    }

    private fun assertFalseSuccess(result: PipelineResult) {
        assertTrue(
            result.errors.any { it.message.contains("com.example.wiz/alta") },
            "unknown mini-app route must remain a blocking error — got: ${result.errors}",
        )
    }
}
