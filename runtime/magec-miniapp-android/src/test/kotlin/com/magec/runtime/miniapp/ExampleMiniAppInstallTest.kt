package com.magec.runtime.miniapp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Instala el ejemplo real `examples/miniapps/dibujo-ia` con el manager de
 * verdad: es el contrato que firma el kit de autoría (packaging, uses,
 * pantallas de plugin y cadenas de acciones).
 */
class ExampleMiniAppInstallTest {

    @TempDir
    lateinit var tempDir: Path

    private val exampleId = "com.magec.miniapps.dibujo"

    private fun exampleDir(): File {
        val root = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: throw IllegalStateException("Repo root not found from ${System.getProperty("user.dir")}")
        return File(root, "examples/miniapps/dibujo-ia")
    }

    /** Empaqueta el directorio tal como lo haría `zip -r` (raíz = manifest + screens). */
    private fun zipOf(dir: File): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            dir.walkTopDown()
                .filter { it.isFile }
                .sortedBy { it.relativeTo(dir).path }
                .forEach { file ->
                    zip.putNextEntry(ZipEntry(file.relativeTo(dir).path))
                    zip.write(file.readBytes())
                    zip.closeEntry()
                }
        }
        return out.toByteArray()
    }

    private fun managerWith(vararg plugins: String): Pair<MiniAppManager, MiniAppRegistry> {
        val registry = MiniAppRegistry(InMemoryMiniAppStorage())
        val manager = MiniAppManager(
            registry = registry,
            verifier = MiniAppVerifier(),
            installRoot = File(tempDir.toFile(), "installed"),
            downloader = { throw IllegalStateException("no download in this test") },
            availablePlugins = { plugins.toSet() },
        )
        return manager to registry
    }

    @Test
    fun `the example installs when the host has its capabilities`() {
        val example = exampleDir()
        assertTrue(example.isDirectory, "falta el ejemplo en ${example.absolutePath}")
        val (manager, registry) = managerWith("canvas", "openai", "tts")

        val installed = manager.installVerifiedPackage(zipOf(example))

        assertEquals(exampleId, installed.id)
        assertEquals(1, registry.getActive().size)
        assertEquals(listOf("canvas", "openai", "tts"), installed.uses)
        assertEquals(
            listOf("inicio", "crear", "lienzo", "detalle", "ayuda"),
            installed.screens,
        )
    }

    @Test
    fun `the example is rejected naming the capability the host lacks`() {
        val (manager, registry) = managerWith("canvas", "tts")

        val error = assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(zipOf(exampleDir()))
        }

        assertTrue(error.message!!.contains("openai"), "got: ${error.message}")
        assertTrue(registry.getActive().isEmpty())
    }

    @Test
    fun `example screens parse with the plugin screen and the nested chain`() {
        val (manager, _) = managerWith("canvas", "openai", "tts")
        manager.installVerifiedPackage(zipOf(exampleDir()))
        val interpreter = MiniAppInterpreter(File(tempDir.toFile(), "installed"))

        val lienzo = interpreter.load(exampleId, "lienzo")
        assertEquals(MiniAppScreenType.PLUGIN, lienzo.type)
        assertEquals("canvas", lienzo.plugin)
        assertEquals("draw", lienzo.screen)

        val crear = interpreter.load(exampleId, "crear")
        assertEquals(2, crear.actions.size)
        val describe = crear.actions[1]
        assertEquals(MiniAppActionType.CALL, describe.type)
        assertEquals("canvas", describe.plugin)
        assertEquals("toBase64", describe.action)

        val converse = describe.onSuccess.single()
        assertEquals("openai", converse.plugin)
        assertEquals("converse", converse.action)
        assertEquals("\${result.base64}", converse.params["imageBase64"])

        val setDescription = converse.onSuccess.single()
        assertEquals(MiniAppActionType.SET, setDescription.type)
        assertEquals("descripcion", setDescription.field)
        assertEquals("\${result.reply}", setDescription.value)
    }
}
