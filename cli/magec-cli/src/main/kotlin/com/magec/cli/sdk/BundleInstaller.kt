package com.magec.cli.sdk

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object BundleInstaller {

    private val magecHome: File
        get() = File(System.getProperty("user.home"), ".magec")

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
        extractResourceDir("bundle/runtime", targetRoot)
        return true
    }

    /**
     * Extracts only the sources of [modulePath] (`<module>/src/main/kotlin`)
     * from the embedded bundle directly into [targetDir] (merged). Returns
     * false when no bundle is present.
     */
    fun extractBundledModule(modulePath: String, targetDir: File): Boolean {
        if (!hasBundledRuntime()) return false
        extractResourceDir("bundle/runtime/$modulePath/src/main/kotlin", targetDir)
        return true
    }

    fun ensureInstalled(): Boolean {
        if (isInstalled) return true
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
        // Un layout legado (solo core en la raíz) se purga para no mezclar.
        val legacy = File(runtimeRoot, "src/main/kotlin")
        if (legacy.exists()) {
            legacy.deleteRecursively()
        }
        runtimeRoot.mkdirs()
        extractResourceDir("bundle/runtime", runtimeRoot)
    }

    private fun installWrapper() {
        wrapperJar.parentFile.mkdirs()
        val stream = javaClass.classLoader.getResourceAsStream("bundle/gradle-wrapper.bin")
            ?: throw IllegalStateException("gradle-wrapper.bin not found in bundle")
        stream.use { input ->
            Files.copy(input, wrapperJar.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun extractResourceDir(resourcePath: String, targetDir: File) {
        val classLoader = javaClass.classLoader
        val indexStream = classLoader.getResourceAsStream("$resourcePath/index.txt")
        if (indexStream != null) {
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
                }
            }
        } else {
            extractResourceDirWalk(resourcePath, targetDir, classLoader)
        }
    }

    private fun extractResourceDirWalk(resourcePath: String, targetDir: File, classLoader: ClassLoader) {
        val uri = classLoader.getResource(resourcePath) ?: return
        when (uri.protocol) {
            "file" -> {
                val dir = File(uri.toURI())
                if (dir.isDirectory) {
                    dir.walkTopDown().filter { it.isFile }.forEach { file ->
                        val relative = file.relativeTo(dir).path
                        val target = File(targetDir, relative)
                        target.parentFile.mkdirs()
                        file.copyTo(target, overwrite = true)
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
                        }
                }
            }
        }
    }
}
