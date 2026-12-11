package com.magec.cli.sdk

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object BundleInstaller {

    /**
     * Directorio base gestionado por el CLI (ver [MagecHome]). Se puede
     * sobrescribir con la propiedad de sistema `magec.home` (tests y entornos
     * aislados).
     */
    private val magecHome: File
        get() = MagecHome.dir

    /**
     * Raíz del árbol de módulos del runtime instalado:
     * `~/.magec/runtime/<modulePath>/src/main/kotlin` — mismo layout que el
     * monorepo (`magec-runtime-android`, `plugins/magec-plugin-*`,
     * `magec-miniapp-android`).
     */
    val runtimeRoot: File
        get() = File(magecHome, "runtime")

    val wrapperJar: File
        get() = File(magecHome, "gradle-wrapper.jar")

    val isInstalled: Boolean
        get() = File(runtimeRoot, "magec-runtime-android/src/main/kotlin").isDirectory && wrapperJar.exists()

    /** Versión del runtime embebido en este CLI (el bundle viaja con él). */
    val runtimeVersion: String
        get() = com.magec.codegen.core.CodegenUtils.PLATFORM_VERSION

    private val versionMarker: File
        get() = File(runtimeRoot, ".runtime-version")

    /** Versión del runtime instalado en disco, o null si no hay marcador. */
    val installedRuntimeVersion: String?
        get() = versionMarker.takeIf { it.isFile }?.readText()?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Lo que debe contener el marcador: `versión+digestDelBundle`. El digest
     * es imprescindible para el desarrollo de la propia plataforma: sin él,
     * recompilar el CLI con runtime modificado pero sin subir
     * `PLATFORM_VERSION` dejaba un `~/.magec/runtime` obsoleto considerado
     * «up to date» (el modo copia compilaba apps contra fuentes viejas).
     * Sin bundle digestible (p. ej. clases sueltas sin recursos), solo versión.
     */
    val expectedMarker: String
        get() = bundledRuntimeDigest()?.let { "$runtimeVersion+$it" } ?: runtimeVersion

    /**
     * La instalación en disco corresponde al runtime empaquetado en este CLI.
     *
     * Sin esta comprobación un `~/.magec/runtime` antiguo sobrevivía para
     * siempre (el modo copia prefería el disco al bundle) y las apps generadas
     * compilaban contra fuentes desincronizadas — p. ej. sin
     * `PluginScreenRoute` ni los plugins nuevos.
     */
    val isUpToDate: Boolean
        get() = isInstalled && installedRuntimeVersion == expectedMarker

    /** True when the running artifact embeds runtime sources under bundle/runtime. */
    fun hasBundledRuntime(): Boolean =
        javaClass.classLoader.getResource("bundle/runtime") != null

    /**
     * Extracts the full runtime bundle (all modules) into [targetRoot].
     * Returns false when no bundle is present.
     *
     * This is the preferred source: it is version-matched to the running CLI
     * and does not depend on the working directory layout.
     */
    fun extractBundledRuntime(targetRoot: File): Boolean {
        if (!hasBundledRuntime()) return false
        return extractResourceDir("bundle/runtime", targetRoot) > 0
    }

    /**
     * Extracts only the sources of [modulePath] (`<module>/src/main/kotlin`)
     * from the embedded bundle directly into [targetDir] (merged). Returns
     * false when no bundle is present.
     */
    fun extractBundledModule(modulePath: String, targetDir: File): Boolean {
        if (!hasBundledRuntime()) return false
        // Devuelve false si el módulo no existe en el bundle: así el llamador
        // puede probar otra fuente en vez de copiar cero ficheros en silencio.
        return extractResourceDir("bundle/runtime/$modulePath/src/main/kotlin", targetDir) > 0
    }

    fun ensureInstalled(): Boolean {
        if (isUpToDate) return true
        return try {
            installRuntime()
            installWrapper()
            true
        } catch (e: Exception) {
            System.err.println("Bundle install failed: ${e.message}")
            false
        }
    }

    private fun installRuntime() {
        // El bundle trae todos los módulos; se instala el árbol completo.
        // Se purga el directorio gestionado antes de extraer: es una caché del
        // CLI y dejar restos de versiones o layouts anteriores mezclaba
        // fuentes (p. ej. plugins ya eliminados o core desincronizado).
        if (runtimeRoot.exists()) {
            runtimeRoot.deleteRecursively()
        }
        runtimeRoot.mkdirs()
        extractResourceDir("bundle/runtime", runtimeRoot)
        versionMarker.writeText(expectedMarker)
    }

    private fun installWrapper() {
        wrapperJar.parentFile.mkdirs()
        val stream = javaClass.classLoader.getResourceAsStream("bundle/gradle-wrapper.bin")
            ?: throw IllegalStateException("gradle-wrapper.bin not found in bundle")
        stream.use { input ->
            Files.copy(input, wrapperJar.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Digest de los ficheros de un módulo dentro del bundle, **sin
     * extraerlo**: la caché de codegen lo usa para detectar cambios en las
     * fuentes del runtime que se copiarán. Devuelve null si el bundle no
     * contiene el módulo.
     */
    fun bundledModuleDigest(modulePath: String): String? =
        collectBundleFiles("bundle/runtime/$modulePath/src/main/kotlin")?.let(::digestOf)

    /** Digest de TODO el árbol `bundle/runtime` (fuente del marcador). */
    fun bundledRuntimeDigest(): String? = collectBundleFiles("bundle/runtime")?.let(::digestOf)

    private fun digestOf(files: List<Pair<String, ByteArray>>): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        files.sortedBy { it.first }.forEach { (name, bytes) ->
            digest.update(name.toByteArray())
            digest.update(bytes)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Reúne (ruta relativa, bytes) de un recurso de directorio del bundle:
     * vía `index.txt` cuando existe (empaquetados formales) o walk del
     * directorio/jar (tests y CLI en desarrollo). Null/empty si no existe.
     */
    private fun collectBundleFiles(resourcePath: String): List<Pair<String, ByteArray>>? {
        val classLoader = javaClass.classLoader
        val files = mutableListOf<Pair<String, ByteArray>>()
        val indexStream = classLoader.getResourceAsStream("$resourcePath/index.txt")
        if (indexStream != null) {
            indexStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) continue
                    val bytes = classLoader.getResourceAsStream("$resourcePath/$trimmed")?.use { it.readBytes() }
                        ?: continue
                    files += trimmed to bytes
                }
            }
            return files.ifEmpty { null }
        }
        val uri = classLoader.getResource(resourcePath) ?: return null
        when (uri.protocol) {
            "file" -> {
                val dir = File(uri.toURI())
                if (!dir.isDirectory) return null
                dir.walkTopDown().filter { it.isFile }.forEach { file ->
                    files += file.relativeTo(dir).path to file.readBytes()
                }
            }
            "jar" -> {
                val jarPath = uri.path.substringAfter("file:").substringBefore("!")
                java.util.jar.JarFile(jarPath).use { jar ->
                    val prefix = "$resourcePath/"
                    jar.entries().asSequence()
                        .filter { it.name.startsWith(prefix) && !it.isDirectory }
                        .forEach { entry ->
                            val relative = entry.name.removePrefix(prefix)
                            files += relative to jar.getInputStream(entry).use { it.readBytes() }
                        }
                }
            }
            else -> return null
        }
        return files.ifEmpty { null }
    }

    /** Extrae un directorio de recursos y devuelve cuántos ficheros escribió. */
    private fun extractResourceDir(resourcePath: String, targetDir: File): Int {
        val classLoader = javaClass.classLoader
        val indexStream = classLoader.getResourceAsStream("$resourcePath/index.txt")
        if (indexStream != null) {
            var written = 0
            indexStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) continue
                    val fileStream = classLoader.getResourceAsStream("$resourcePath/$trimmed") ?: continue
                    val targetFile = File(targetDir, trimmed)
                    targetFile.parentFile.mkdirs()
                    fileStream.use { input ->
                        Files.copy(input, targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    }
                    written++
                }
            }
            return written
        }
        return extractResourceDirWalk(resourcePath, targetDir, classLoader)
    }

    private fun extractResourceDirWalk(resourcePath: String, targetDir: File, classLoader: ClassLoader): Int {
        var written = 0
        val uri = classLoader.getResource(resourcePath) ?: return 0
        when (uri.protocol) {
            "file" -> {
                val dir = File(uri.toURI())
                if (dir.isDirectory) {
                    dir.walkTopDown().filter { it.isFile }.forEach { file ->
                        val relative = file.relativeTo(dir).path
                        val target = File(targetDir, relative)
                        target.parentFile.mkdirs()
                        file.copyTo(target, overwrite = true)
                        written++
                    }
                }
            }
            "jar" -> {
                val jarPath = uri.path.substringAfter("file:").substringBefore("!")
                java.util.jar.JarFile(jarPath).use { jar ->
                    val prefix = "$resourcePath/"
                    jar.entries().asSequence()
                        .filter { it.name.startsWith(prefix) && !it.isDirectory }
                        .forEach { entry ->
                            val relative = entry.name.removePrefix(prefix)
                            val target = File(targetDir, relative)
                            target.parentFile.mkdirs()
                            jar.getInputStream(entry).use { input ->
                                Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                            }
                            written++
                        }
                }
            }
        }
        return written
    }
}
