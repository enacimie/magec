package com.simploid.cli.sdk

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object BundleInstaller {

    private val simploidHome: File
        get() = File(System.getProperty("user.home"), ".simploid")

    val runtimeDir: File
        get() = File(simploidHome, "runtime/src/main/kotlin")

    val wrapperJar: File
        get() = File(simploidHome, "gradle-wrapper.jar")

    val isInstalled: Boolean
        get() = runtimeDir.exists() && wrapperJar.exists()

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
        val targetDir = runtimeDir
        targetDir.mkdirs()
        extractResourceDir("bundle/runtime", targetDir)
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
