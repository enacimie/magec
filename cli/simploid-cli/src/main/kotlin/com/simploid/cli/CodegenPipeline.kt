package com.simploid.cli

import com.simploid.cli.sdk.SdkManager
import com.simploid.codegen.app.AppGenerator
import com.simploid.codegen.app.ResourceGenerator
import com.simploid.codegen.app.RulesGenerator
import com.simploid.codegen.app.TranslationManifestGenerator
import com.simploid.codegen.entity.EntityGenerator
import com.simploid.codegen.gradle.GradleGenerator
import com.simploid.codegen.screen.ScreenGenerator
import com.simploid.dsl.model.AppSpec
import com.simploid.dsl.parser.AppSpecParser
import com.simploid.dsl.parser.ValidationError
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

data class PipelineResult(
    val success: Boolean,
    val spec: AppSpec? = null,
    val errors: List<ValidationError> = emptyList(),
    val generatedFiles: List<Path> = emptyList(),
    val outputDir: Path? = null,
)

class CodegenPipeline(
    private val projectDir: File,
    private val env: String = "dev",
) {

    private val appYamlFile = File(projectDir, "app.yaml")
    private val outputDir = File(projectDir, ".android-generated").toPath()

    fun execute(): PipelineResult {
        if (!appYamlFile.exists()) {
            return PipelineResult(
                success = false,
                errors = listOf(ValidationError("app.yaml not found", "app.yaml")),
            )
        }

        val parseResult = AppSpecParser().parseAndValidate(appYamlFile.readText())

        val (spec, validationErrors) = parseResult.getOrElse { e ->
            return PipelineResult(
                success = false,
                errors = listOf(ValidationError(e.message ?: "Parse error", "app.yaml")),
            )
        }

        val blockingErrors = validationErrors.filter { isBlocking(it) }
        if (blockingErrors.isNotEmpty()) {
            return PipelineResult(
                success = false,
                spec = spec,
                errors = blockingErrors,
            )
        }

        cleanOutputDir()
        Files.createDirectories(outputDir)

        val generatedFiles = mutableListOf<Path>()

        generatedFiles.addAll(GradleGenerator().generate(spec, outputDir))
        generatedFiles.addAll(EntityGenerator().generate(spec, outputDir.resolve("app/src/main/java")))
        generatedFiles.addAll(ScreenGenerator().generate(spec, outputDir.resolve("app/src/main/java")))
        generatedFiles.addAll(AppGenerator().generate(spec, outputDir.resolve("app/src/main/java")))
        generatedFiles.addAll(RulesGenerator().generate(spec, outputDir.resolve("app/src/main/java")))
        generatedFiles.addAll(ResourceGenerator().generate(spec, outputDir))
        generatedFiles.addAll(TranslationManifestGenerator().generate(spec, outputDir))

        generateManifest(spec)
        copyAssets(spec)
        copyRuntimeSources()
        copyGradleWrapper()
        SdkManager.writeLocalProperties(outputDir.toFile())

        return PipelineResult(
            success = true,
            spec = spec,
            errors = validationErrors,
            generatedFiles = generatedFiles,
            outputDir = outputDir,
        )
    }

    private fun isBlocking(error: ValidationError): Boolean {
        return true
    }

    private fun cleanOutputDir() {
        val dir = outputDir.toFile()
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    private fun generateManifest(spec: AppSpec) {
        val manifestDir = outputDir.resolve("app/src/main")
        Files.createDirectories(manifestDir)

        val permissions = buildList {
            if (spec.use.contains("internet")) {
                add("android.permission.INTERNET")
                add("android.permission.ACCESS_NETWORK_STATE")
            }
            if (spec.use.contains("camera")) {
                add("android.permission.CAMERA")
            }
            if (spec.use.contains("notifications")) {
                add("android.permission.POST_NOTIFICATIONS")
            }
            if (spec.use.contains("location")) {
                add("android.permission.ACCESS_FINE_LOCATION")
                add("android.permission.ACCESS_COARSE_LOCATION")
            }
            if (spec.use.contains("locationBackground")) {
                add("android.permission.ACCESS_BACKGROUND_LOCATION")
            }
            if (spec.use.contains("biometrics")) {
                add("android.permission.USE_BIOMETRIC")
            }
            if (spec.use.contains("storage")) {
                add("android.permission.READ_MEDIA_IMAGES")
                add("android.permission.READ_MEDIA_VIDEO")
            }
            if (spec.use.contains("bluetooth")) {
                add("android.permission.BLUETOOTH_CONNECT")
                add("android.permission.BLUETOOTH_SCAN")
            }
            if (spec.use.contains("alarms")) {
                add("android.permission.SCHEDULE_EXACT_ALARM")
            }
        }

        val pkg = spec.app.id
        val manifest = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">")
            appendLine()
            for (perm in permissions) {
                appendLine("    <uses-permission android:name=\"$perm\" />")
            }
            if (spec.use.contains("camera")) {
                appendLine("    <uses-feature android:name=\"android.hardware.camera\" android:required=\"false\" />")
            }
            appendLine()
            appendLine("    <application")
            appendLine("        android:name=\"${pkg}.generated.SimploidApp\"")
            appendLine("        android:allowBackup=\"true\"")
            appendLine("        android:icon=\"@mipmap/ic_launcher\"")
            appendLine("        android:label=\"${spec.app.name}\"")
            appendLine("        android:supportsRtl=\"true\"")
            appendLine("        android:theme=\"@style/Theme.Simploid\">")
            appendLine()
            appendLine("        <activity")
            appendLine("            android:name=\"${pkg}.generated.MainActivity\"")
            appendLine("            android:exported=\"true\"")
            appendLine("            android:theme=\"@style/Theme.Simploid\">")
            appendLine("            <intent-filter>")
            appendLine("                <action android:name=\"android.intent.action.MAIN\" />")
            appendLine("                <category android:name=\"android.intent.category.LAUNCHER\" />")
            appendLine("            </intent-filter>")
            appendLine("        </activity>")
            appendLine("    </application>")
            appendLine("</manifest>")
        }

        Files.writeString(manifestDir.resolve("AndroidManifest.xml"), manifest)
    }

    private fun copyAssets(spec: AppSpec) {
        val assetsDir = File(projectDir, "assets")
        val resDir = outputDir.resolve("app/src/main/res")
        Files.createDirectories(resDir)

        val iconFile = File(assetsDir, "icon.png")
        if (assetsDir.exists() && iconFile.exists()) {
            val mipmapDir = resDir.resolve("mipmap-hdpi")
            Files.createDirectories(mipmapDir)
            Files.copy(iconFile.toPath(), mipmapDir.resolve("ic_launcher.png"))
        } else {
            generateDefaultIcon(resDir, spec)
        }
    }

    private fun generateDefaultIcon(resDir: Path, spec: AppSpec) {
        val primaryColor = spec.theme?.primary ?: "#2563EB"
        val valuesDir = resDir.resolve("values")
        Files.createDirectories(valuesDir)
        Files.writeString(valuesDir.resolve("ic_launcher_background.xml"), """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">$primaryColor</color>
</resources>
""")

        val drawableDir = resDir.resolve("drawable")
        Files.createDirectories(drawableDir)
        Files.writeString(drawableDir.resolve("ic_launcher_foreground.xml"), """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M54,30 L54,78 M38,42 L54,30 L70,42 M38,54 L54,42 L70,54 M38,66 L54,54 L70,66"
        android:strokeWidth="4"
        android:strokeColor="#FFFFFF"/>
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M42,36 h24 v4 h-24 z M42,48 h24 v4 h-24 z M42,60 h24 v4 h-24 z M42,72 h16 v4 h-16 z"/>
</vector>
""")

        val mipmapDir = resDir.resolve("mipmap-anydpi-v26")
        Files.createDirectories(mipmapDir)
        Files.writeString(mipmapDir.resolve("ic_launcher.xml"), """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
</adaptive-icon>
""")
    }

    private fun copyRuntimeSources() {
        val runtimeSrc = findRuntimeSource() ?: return
        val targetDir = outputDir.resolve("simploid-runtime/src/main/kotlin")
        Files.createDirectories(targetDir)
        runtimeSrc.copyRecursively(targetDir.toFile(), overwrite = true)

        val manifestTarget = outputDir.resolve("simploid-runtime/src/main")
        Files.createDirectories(manifestTarget)
        val manifestContent = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" />
"""
        Files.writeString(manifestTarget.resolve("AndroidManifest.xml"), manifestContent)
    }

    private fun findRuntimeSource(): File? {
        val candidates = listOf(
            File(projectDir, "../runtime/simploid-runtime-android/src/main/kotlin"),
            File(projectDir, "../../runtime/simploid-runtime-android/src/main/kotlin"),
            File(projectDir, "../../../runtime/simploid-runtime-android/src/main/kotlin"),
            com.simploid.cli.sdk.BundleInstaller.runtimeDir,
        )
        return candidates.firstOrNull { it.exists() }
    }

    private fun copyGradleWrapper() {
        val wrapperJar = findWrapperJar() ?: return
        val targetDir = outputDir.resolve("gradle/wrapper")
        Files.createDirectories(targetDir)
        Files.copy(wrapperJar.toPath(), targetDir.resolve("gradle-wrapper.jar"), java.nio.file.StandardCopyOption.REPLACE_EXISTING)

        val gradlewTarget = outputDir.resolve("gradlew")
        val monorepoGradlew = findMonorepoGradlew()
        if (monorepoGradlew != null && monorepoGradlew.exists()) {
            Files.copy(monorepoGradlew.toPath(), gradlewTarget, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            gradlewTarget.toFile().setExecutable(true)
        } else {
            generateGradlewScript(gradlewTarget)
        }
    }

    private fun findWrapperJar(): File? {
        val candidates = listOf(
            File(projectDir, "../gradle/wrapper/gradle-wrapper.jar"),
            File(projectDir, "../../gradle/wrapper/gradle-wrapper.jar"),
            File(projectDir, "../../../gradle/wrapper/gradle-wrapper.jar"),
            com.simploid.cli.sdk.BundleInstaller.wrapperJar,
        )
        return candidates.firstOrNull { it.exists() }
    }

    private fun findMonorepoGradlew(): File? {
        val candidates = listOf(
            File(projectDir, "../gradlew"),
            File(projectDir, "../../gradlew"),
            File(projectDir, "../../../gradlew"),
        )
        return candidates.firstOrNull { it.exists() }
    }

    private fun generateGradlewScript(target: Path) {
        val content = """#!/bin/sh
APP_HOME=${'$'}(cd "${'$'}(dirname "${'$'}0")" && pwd -P)
CLASSPATH=${'$'}APP_HOME/gradle/wrapper/gradle-wrapper.jar
exec java -Xmx64m -Xms64m -classpath "${'$'}CLASSPATH" org.gradle.wrapper.GradleWrapperMain "${'$'}@"
"""
        Files.writeString(target, content)
        target.toFile().setExecutable(true)
    }
}