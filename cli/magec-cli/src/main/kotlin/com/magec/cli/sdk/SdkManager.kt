package com.magec.cli.sdk

import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.nio.file.Files
import java.util.zip.ZipInputStream

object SdkManager {

    private val magecHome: File
        get() = File(System.getProperty("user.home"), ".magec")

    val sdkRoot: File
        get() = File(magecHome, "android-sdk")

    private val cmdlineToolsDir: File
        get() = File(sdkRoot, "cmdline-tools/latest")

    private val sdkManagerBin: File
        get() = File(cmdlineToolsDir, "bin/sdkmanager")

    val isInstalled: Boolean
        get() = File(sdkRoot, "platforms/android-35").exists() &&
                File(sdkRoot, "build-tools").exists()

    val needsInstall: Boolean
        get() = !isInstalled

    fun ensureSdk(compileSdk: Int = 35, buildTools: String = "35.0.0"): SdkResult {
        if (isInstalled) return SdkResult.Success(sdkRoot)

        return try {
            magecHome.mkdirs()
            sdkRoot.mkdirs()

            if (!cmdlineToolsDir.exists()) {
                downloadCmdlineTools()
            }

            installPackages(compileSdk, buildTools)
            acceptLicenses()

            if (isInstalled) SdkResult.Success(sdkRoot)
            else SdkResult.Error("SDK installation incomplete")
        } catch (e: Exception) {
            SdkResult.Error("SDK installation failed: ${e.message}", e)
        }
    }

    private fun downloadCmdlineTools() {
        val os = detectOs()
        val url = "https://dl.google.com/android/repository/commandlinetools-$os-11076708_latest.zip"
        val zipFile = File(magecHome, "cmdline-tools.zip")

        println("  Downloading Android command-line tools...")
        URI(url).toURL().openStream().use { input ->
            FileOutputStream(zipFile).use { output ->
                input.copyTo(output)
            }
        }

        println("  Extracting...")
        val tempDir = File(magecHome, "cmdline-tools-tmp")
        tempDir.mkdirs()
        unzip(zipFile, tempDir)
        zipFile.delete()

        val extracted = File(tempDir, "cmdline-tools")
        cmdlineToolsDir.parentFile.mkdirs()
        if (cmdlineToolsDir.exists()) cmdlineToolsDir.deleteRecursively()
        extracted.renameTo(cmdlineToolsDir)
        tempDir.deleteRecursively()

        sdkManagerBin.setExecutable(true)
    }

    private fun installPackages(compileSdk: Int, buildTools: String) {
        println("  Installing platform android-$compileSdk + build-tools $buildTools...")
        runSdkManager(
            "platforms;android-$compileSdk",
            "build-tools;$buildTools",
            "platform-tools",
        )
    }

    private fun acceptLicenses() {
        println("  Accepting licenses...")
        val process = ProcessBuilder(sdkManagerBin.absolutePath, "--sdk_root=${sdkRoot.absolutePath}", "--licenses")
            .directory(sdkRoot)
            .redirectErrorStream(true)
            .start()
        process.outputStream.use { it.write("y\ny\ny\ny\ny\ny\ny\ny\n".toByteArray()) }
        val output = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            val tail = output.lineSequence().lastOrNull { it.isNotBlank() }?.take(200) ?: "no output"
            throw IllegalStateException("License acceptance failed (exit $exitCode): $tail")
        }
    }

    private fun runSdkManager(vararg packages: String) {
        val cmd = mutableListOf(sdkManagerBin.absolutePath, "--sdk_root=${sdkRoot.absolutePath}")
        cmd.addAll(packages)

        val process = ProcessBuilder(cmd)
            .directory(sdkRoot)
            .redirectErrorStream(true)
            .start()

        process.outputStream.use { it.write("y\ny\ny\ny\n".toByteArray()) }
        val output = process.inputStream.bufferedReader().readText()
        val exitCode = process.waitFor()

        if (exitCode != 0) {
            throw RuntimeException("sdkmanager failed (exit $exitCode): $output")
        }
    }

    fun writeLocalProperties(projectDir: File) {
        val content = "sdk.dir=${sdkRoot.absolutePath}\n"
        File(projectDir, "local.properties").writeText(content)
    }

    fun gradleEnvironment(): Map<String, String> {
        return mapOf(
            "ANDROID_HOME" to sdkRoot.absolutePath,
            "ANDROID_SDK_ROOT" to sdkRoot.absolutePath,
        )
    }

    private fun detectOs(): String {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("linux") -> "linux"
            os.contains("mac") || os.contains("darwin") -> "mac"
            os.contains("win") -> "win"
            else -> "linux"
        }
    }

    private fun unzip(zipFile: File, destDir: File) {
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile.mkdirs()
                    outFile.outputStream().use { zis.copyTo(it) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}

sealed class SdkResult {
    data class Success(val sdkPath: File) : SdkResult()
    data class Error(val message: String, val cause: Exception? = null) : SdkResult()
}
