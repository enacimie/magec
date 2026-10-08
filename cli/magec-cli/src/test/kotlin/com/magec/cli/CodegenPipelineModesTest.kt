package com.magec.cli

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * Cobertura de ambos modos de consumo del runtime (auditoría M4).
 *
 * El modo por defecto se resuelve contra el `~/.m2` de la máquina, así
 * que los tests que no fijan modo cubren un modo u otro según dónde
 * corran. Estos tests fijan el modo explícitamente y son deterministas
 * en cualquier máquina:
 * - artefacto: sin dependencia del filesystem (un AAR ausente entra en
 *   el digest como "missing", no falla);
 * - copia: con un runtime ficticio hermano (precedencia dev, antes que
 *   bundle/caché), sin tocar el checkout real.
 */
class CodegenPipelineModesTest {

    @TempDir
    lateinit var tempDir: Path

    private fun minimalYaml() = """
        schema: "1.0"
        app:
          name: Modes App
          id: com.example.modes
          version: "1.0.0"
          versionCode: 1
        entities:
          Note:
            fields:
              body: {type: text, required: true}
        screens:
          NoteList:
            type: list
            entity: Note
          NoteDetail:
            type: detail
            entity: Note
            fields: [body]
        navigation:
          start: NoteList
          type: stack
          routes:
            NoteDetail:
              screen: NoteDetail
              params: {id: string}
    """.trimIndent()

    /** Proyecto aislado por modo (directorios de salida independientes). */
    private fun projectFor(mode: String): File {
        val project = File(tempDir.toFile(), "proj-$mode")
        project.mkdirs()
        File(project, "app.yaml").writeText(minimalYaml())
        return project
    }

    /** Runtime ficticio hermano (precedencia dev del modo copia). */
    private fun fakeRuntimeSibling(project: File) {
        val core = File(project.parentFile, "runtime/magec-runtime-android/src/main/kotlin")
        core.mkdirs()
        File(core, "Core.kt").writeText("package com.magec.runtime\n\nobject Core\n")
    }

    private fun relativePaths(outputDir: Path, generated: List<Path>): Set<String> =
        generated.map { outputDir.relativize(it).toString() }.toSet()

    @Test
    fun `artifact mode declares maven dependencies and copies no sources`() {
        val project = projectFor("artifact")
        val result = CodegenPipeline(project, useRuntimeArtifact = true).execute()
        assertTrue(result.success, "Pipeline failed: ${result.errors}")

        val settings = Files.readString(result.outputDir!!.resolve("settings.gradle.kts"))
        assertTrue(settings.contains("mavenLocal()"), "artifact mode must use mavenLocal — got:\n$settings")
        assertFalse(
            settings.contains("include(\":magec-runtime\")"),
            "artifact mode must not include copied sources — got:\n$settings",
        )
        val appBuild = Files.readString(result.outputDir!!.resolve("app/build.gradle.kts"))
        assertTrue(
            appBuild.contains("com.magec:magec-runtime-android"),
            "artifact mode must depend on the published AAR — got:\n$appBuild",
        )
        assertFalse(
            Files.exists(result.outputDir!!.resolve("magec-runtime")),
            "artifact mode must not copy runtime sources",
        )
    }

    @Test
    fun `copy mode declares a project dependency and copies sources`() {
        val project = projectFor("copy")
        fakeRuntimeSibling(project)
        val result = CodegenPipeline(project, useRuntimeArtifact = false).execute()
        assertTrue(result.success, "Pipeline failed: ${result.errors}")

        val settings = Files.readString(result.outputDir!!.resolve("settings.gradle.kts"))
        assertTrue(
            settings.contains("include(\":magec-runtime\")"),
            "copy mode must include the copied module — got:\n$settings",
        )
        val appBuild = Files.readString(result.outputDir!!.resolve("app/build.gradle.kts"))
        assertTrue(
            appBuild.contains("project(\":magec-runtime\")"),
            "copy mode must depend on the copied project — got:\n$appBuild",
        )
        val copied = result.outputDir!!.resolve("magec-runtime/src/main/kotlin")
        val ktFiles = copied.toFile().walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(
            ktFiles.isNotEmpty(),
            "copy mode must copy runtime sources into magec-runtime/",
        )
    }

    @Test
    fun `both modes generate identical app code`() {
        val artifactProject = projectFor("parity-artifact")
        val artifact = CodegenPipeline(artifactProject, useRuntimeArtifact = true).execute()
        assertTrue(artifact.success, "Pipeline failed: ${artifact.errors}")

        val copyProject = projectFor("parity-copy")
        fakeRuntimeSibling(copyProject)
        val copy = CodegenPipeline(copyProject, useRuntimeArtifact = false).execute()
        assertTrue(copy.success, "Pipeline failed: ${copy.errors}")

        // Mismo conjunto de ficheros generados en ambos modos, salvo el
        // build del módulo copiado (solo existe en modo copia).
        val artifactPaths = relativePaths(artifact.outputDir!!, artifact.generatedFiles)
        val copyPaths = relativePaths(copy.outputDir!!, copy.generatedFiles)
        assertEquals(
            artifactPaths + "magec-runtime/build.gradle.kts",
            copyPaths,
            "both modes must generate the same file set (plus the copied module build)",
        )

        // Mismo contenido en el código de app (los .kt generados; los
        // ficheros gradle .kts divergen por construcción según el modo).
        val appCode = artifact.generatedFiles
            .map { artifact.outputDir!!.relativize(it).toString() }
            .filter { it.endsWith(".kt") && !it.contains("magec-runtime") }
        assertTrue(appCode.isNotEmpty(), "expected generated Kotlin app code")
        for (relative in appCode) {
            val fromArtifact = Files.readString(artifact.outputDir!!.resolve(relative))
            val fromCopy = Files.readString(copy.outputDir!!.resolve(relative))
            assertEquals(fromArtifact, fromCopy, "divergence in $relative between modes")
        }
    }
}
