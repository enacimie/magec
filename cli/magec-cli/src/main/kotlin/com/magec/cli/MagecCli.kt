package com.magec.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * Fails the current command with a non-zero exit code.
 * Clikt turns CliktError into System.exit(statusCode).
 */
private fun fail(message: String, code: Int = 1): Nothing = throw CliktError(message, statusCode = code)

/**
 * Generated Gradle project directory. Single source is
 * [CodegenPipeline.OUTPUT_DIR_NAME]; aliased here so the many CLI paths
 * (build/run/test/clean/translate) can never drift apart.
 */
private const val GENERATED_DIR = CodegenPipeline.OUTPUT_DIR_NAME

/**
 * Output level for the whole CLI, set by the root command from the global
 * `--verbose`/`--quiet` flags (Clikt runs the parent's `run()` before the
 * subcommand's, so this is populated before any output happens).
 */
internal object CliOutput {
    var quiet = false
    var verbose = false
}

/**
 * Result/error line. `--quiet` suppresses stdout (results included); errors
 * (`err = true`) always reach stderr, so a silent run still reports failures.
 */
private fun emit(message: Any?, err: Boolean = false) {
    if (CliOutput.quiet && !err) return
    val text = message?.toString() ?: ""
    if (err) System.err.println(text) else System.out.println(text)
}

/** Extra diagnostics, shown only with `--verbose` (stderr, never suppressed). */
private fun debug(message: Any?) {
    if (!CliOutput.verbose) return
    System.err.println(message?.toString() ?: "")
}

/** Resolves adb from ~/.magec first, falling back to PATH. */
private fun adbPath(): String {
    val localAdb = File(com.magec.cli.sdk.MagecHome.dir, "android-sdk/platform-tools/adb")
    return if (localAdb.exists()) localAdb.absolutePath else "adb"
}

/**
 * Sanitizes a project/app name into a valid applicationId segment:
 * lowercase alphanumerics only, never empty, never starting with a
 * digit (pattern enforced later by SemanticValidator.validateAppId).
 * Shared by `init` and `create` so both scaffold identical ids.
 */
private fun appIdSegment(name: String): String {
    val cleaned = name.lowercase().replace(Regex("[^a-z0-9]"), "")
    return when {
        cleaned.isEmpty() -> "app"
        cleaned[0] !in 'a'..'z' -> "app$cleaned"
        else -> cleaned
    }
}

/**
 * Validates `app.yaml` with the same parser `build` uses (syntax + semantics,
 * not just existence) so `doctor` fails exactly when a build would.
 * Returns `(ok, human detail)`.
 */
internal fun checkAppYaml(file: File): Pair<Boolean, String> {
    if (!file.exists()) return false to "not found → magec init"
    val parsed = com.magec.dsl.parser.AppSpecParser().parseAndValidate(file.readText())
    return parsed.fold(
        onSuccess = { (_, errors) ->
            if (errors.isEmpty()) {
                true to "valid"
            } else {
                false to "${errors.size} issue(s): ${errors.first().message}"
            }
        },
        onFailure = { e -> false to "parse error: ${e.message}" },
    )
}

class MagecCli : CliktCommand(name = "magec") {
    private val verbose by option(
        "-v", "--verbose",
        help = "Show extra diagnostics (full Gradle output, cache decisions)",
    ).flag()

    private val quiet by option(
        "-q", "--quiet",
        help = "Only print errors (suppress normal output)",
    ).flag()

    override fun run() {
        applyOutputFlags(verbose, quiet)
    }
}

/**
 * Base for every `magec` subcommand. Declares the shared `--verbose`/`--quiet`
 * flags so they also work **after** the subcommand name (`magec build --quiet`,
 * not just `magec --quiet build`), and applies them before the command body.
 */
abstract class MagecSubcommand(name: String) : CliktCommand(name = name) {
    private val verbose by option(
        "-v", "--verbose",
        help = "Show extra diagnostics (full Gradle output, cache decisions)",
    ).flag()

    private val quiet by option(
        "-q", "--quiet",
        help = "Only print errors (suppress normal output)",
    ).flag()

    final override fun run() {
        // A parent flag (`magec --quiet build`) and a subcommand flag both
        // feed the same global state; only set what was actually passed.
        if (verbose) CliOutput.verbose = true
        if (quiet) CliOutput.quiet = true
        if (CliOutput.verbose && CliOutput.quiet) {
            fail("--verbose and --quiet are mutually exclusive")
        }
        runCommand()
    }

    protected abstract fun runCommand()
}

/** Shared validation/assignment for the `--verbose`/`--quiet` flags. */
private fun applyOutputFlags(verbose: Boolean, quiet: Boolean) {
    if (verbose && quiet) fail("--verbose and --quiet are mutually exclusive")
    CliOutput.verbose = verbose
    CliOutput.quiet = quiet
}

class InitCommand : MagecSubcommand(name = "init") {
    val yes by option("-y", "--yes", help = "Skip prompts, use defaults").flag()

    override fun runCommand() {
        val dir = File(".")
        val appYaml = File(dir, "app.yaml")
        if (appYaml.exists()) {
            emit("app.yaml already exists. Skipping init.")
            return
        }

        File(dir, "assets").mkdirs()
        File(dir, "extensions/src/main/kotlin").mkdirs()
        val gitignore = File(dir, ".gitignore")
        if (!gitignore.exists()) {
            gitignore.writeText(
                """
                |$GENERATED_DIR/
                |.env.local
                |local.properties
                |*.jks
                |*.keystore
                |build/
                """.trimMargin()
            )
        }

        val appName: String
        val appId: String
        val entityName: String
        val navType: String

        if (yes) {
            val dirName = dir.canonicalFile.name
            appName = dirName.replaceFirstChar { it.uppercase() }
            appId = "com.magec.apps.${appIdSegment(dirName)}"
            entityName = "Item"
            navType = "stack"
        } else {
            emit("Magec Project Setup")
            emit("======================")
            emit("")

            val defaultName = dir.canonicalFile.name.replaceFirstChar { it.uppercase() }
            appName = prompt("App name", defaultName)

            val defaultId = "com.magec.apps.${appIdSegment(appName)}"
            appId = prompt("App ID (reverse domain)", defaultId)

            entityName = prompt("Primary entity name", "Item")

            emit("")
            emit("Navigation type:")
            emit("  1) stack (default)")
            emit("  2) bottomTabs")
            emit("  3) drawer")
            val navChoice = prompt("Choose", "1")
            navType = when (navChoice.trim()) {
                "2", "bottomTabs" -> "bottomTabs"
                "3", "drawer" -> "drawer"
                else -> "stack"
            }
        }

        val yaml = buildInitYaml(appName, appId, entityName, navType)
        appYaml.writeText(yaml)

        emit("")
        emit("Initialized Magec project:")
        emit("  app.yaml        — $appName ($appId)")
        emit("  assets/")
        emit("  extensions/")
        emit("  .gitignore")
        emit("")
        emit("Next: magec run")
    }

    private fun prompt(label: String, default: String): String {
        print("$label [$default]: ")
        System.out.flush()
        val input = readlnOrNull()?.trim()
        return if (input.isNullOrEmpty()) default else input
    }

    private fun buildInitYaml(appName: String, appId: String, entity: String, navType: String): String {
        val listScreen = "Home"
        val formScreen = "${entity}Form"
        val detailScreen = "${entity}Detail"

        val tabs = if (navType == "bottomTabs") {
            """
            |  tabs:
            |    - label: Home
            |      icon: home
            |      route: Home
            |    - label: Settings
            |      icon: settings
            |      route: Settings
            """.trimMargin()
        } else ""

        val settingsScreen = if (navType == "bottomTabs") {
            """
            |
            |  Settings:
            |    type: settings
            |    label: Settings
            |    sections:
            |      - title: General
            |        fields:
            |          - theme
            """.trimMargin()
        } else ""

        val settingsRoute = if (navType == "bottomTabs") {
            """
            |    Settings:
            |      screen: Settings
            """.trimMargin()
        } else ""

        return buildString {
            appendLine("""schema: "1.0"""")
            appendLine()
            appendLine("app:")
            appendLine("  name: $appName")
            appendLine("  id: $appId")
            appendLine("  version: 1.0.0")
            appendLine("  versionCode: 1")
            appendLine("  minSdk: 26")
            appendLine("  targetSdk: latest")
            appendLine()
            appendLine("theme:")
            appendLine("""  primary: "#2563EB"""")
            appendLine("""  secondary: "#7C3AED"""")
            appendLine("  darkMode: system")
            appendLine("  rounding: medium")
            appendLine()
            appendLine("use:")
            appendLine("  - internet")
            appendLine()
            appendLine("entities:")
            appendLine("  $entity:")
            appendLine("    label: $entity")
            appendLine("    pluralLabel: ${entity}s")
            appendLine("    fields:")
            appendLine("      title:")
            appendLine("        type: text")
            appendLine("        required: true")
            appendLine("        label: Title")
            appendLine("      notes:")
            appendLine("        type: longText")
            appendLine("        label: Notes")
            appendLine("      done:")
            appendLine("        type: boolean")
            appendLine("        default: \"false\"")
            appendLine("        label: Completed")
            appendLine()
            appendLine("screens:")
            appendLine("  $listScreen:")
            appendLine("    type: list")
            appendLine("    entity: $entity")
            appendLine("    label: ${entity}s")
            appendLine("    search:")
            appendLine("      - title")
            appendLine("    items:")
            appendLine("      title: title")
            appendLine("      subtitle: notes")
            appendLine("      trailing: done")
            appendLine("    empty:")
            appendLine("      icon: inbox")
            appendLine("      title: No ${entity.lowercase()}s yet")
            appendLine("      message: Tap + to create one")
            appendLine("    actions:")
            appendLine("      - type: navigate")
            appendLine("        label: Add")
            appendLine("        icon: add")
            appendLine("        route: $formScreen")
            appendLine()
            appendLine("  $formScreen:")
            appendLine("    type: form")
            appendLine("    entity: $entity")
            appendLine("    label: New $entity")
            appendLine("    fields:")
            appendLine("      - title")
            appendLine("      - notes")
            appendLine("      - done")
            appendLine("    layout: vertical")
            appendLine("    onSave:")
            appendLine("      - type: save")
            appendLine("        validate: true")
            appendLine("      - type: back")
            appendLine()
            appendLine("  $detailScreen:")
            appendLine("    type: detail")
            appendLine("    entity: $entity")
            appendLine("    label: $entity")
            appendLine("    actions:")
            appendLine("      - type: navigate")
            appendLine("        label: Edit")
            appendLine("        icon: edit")
            appendLine("        route: $formScreen")
            appendLine("      - type: delete")
            appendLine("        label: Delete")
            appendLine("        icon: delete")
            appendLine("        confirm: Delete this ${entity.lowercase()}?")
            appendLine(settingsScreen)
            appendLine()
            appendLine("navigation:")
            appendLine("  start: $listScreen")
            appendLine("  type: $navType")
            if (tabs.isNotEmpty()) appendLine(tabs)
            appendLine("  routes:")
            appendLine("    $formScreen:")
            appendLine("      screen: $formScreen")
            appendLine("    $detailScreen:")
            appendLine("      screen: $detailScreen")
            if (settingsRoute.isNotEmpty()) appendLine(settingsRoute)
        }
    }
}

class CreateCommand : MagecSubcommand(name = "create") {
    val name by argument(help = "Project name")
    override fun runCommand() {
        val dir = File(name)
        if (dir.exists()) fail("Directory '$name' already exists.")
        dir.mkdirs()
        File(dir, "assets").mkdirs()
        File(dir, "extensions/src/main/kotlin").mkdirs()

        val appId = "com.magec.apps.${appIdSegment(name)}"
        val template = """
            |schema: "1.0"
            |
            |app:
            |  name: ${name.replaceFirstChar { it.uppercase() }}
            |  id: $appId
            |  version: 1.0.0
            |  versionCode: 1
            |  minSdk: 26
            |  targetSdk: latest
            |
            |theme:
            |  primary: "#2563EB"
            |  secondary: "#7C3AED"
            |  darkMode: system
            |  rounding: medium
            |
            |entities:
            |  Task:
            |    label: Task
            |    pluralLabel: Tasks
            |    fields:
            |      title:
            |        type: text
            |        required: true
            |        label: Title
            |      done:
            |        type: boolean
            |        default: false
            |        label: Completed
            |
            |screens:
            |  Home:
            |    type: list
            |    entity: Task
            |    label: Tasks
            |    items:
            |      title: title
            |      trailing: done
            |    empty:
            |      icon: task
            |      title: No tasks yet
            |    actions:
            |      - type: navigate
            |        label: Add
            |        icon: add
            |        route: TaskForm
            |
            |  TaskForm:
            |    type: form
            |    entity: Task
            |    label: New Task
            |    fields:
            |      - title
            |      - done
            |    layout: vertical
            |    onSave:
            |      - type: save
            |        validate: true
            |      - type: back
            |
            |navigation:
            |  start: Home
            |  type: stack
            |  routes:
            |    TaskForm:
            |      screen: TaskForm
        """.trimMargin()

        File(dir, "app.yaml").writeText(template)
        File(dir, ".gitignore").writeText(
            """
            |$GENERATED_DIR/
            |.env.local
            |local.properties
            |*.jks
            |*.keystore
            |build/
            """.trimMargin()
        )

        emit("Created project '$name'")
        emit("  $name/app.yaml")
        emit("  $name/assets/")
        emit("  $name/extensions/")
        emit("")
        emit("Next steps:")
        emit("  cd $name")
        emit("  magec run")
    }
}

class DoctorCommand : MagecSubcommand(name = "doctor") {
    val fix by option("--fix", help = "Auto-fix detected issues").flag()
    override fun runCommand() {
        emit("Magec Doctor")
        emit("===============")
        emit("")

        // AGP 8.9 requires JDK 17+; a bare java.home check is always true.
        val javaVersion = System.getProperty("java.version") ?: "unknown"
        val javaMajor = javaVersion.substringBefore('.').toIntOrNull() ?: 0
        check(
            javaMajor >= 17,
            "JDK 17+",
            if (javaMajor >= 17) "$javaVersion" else "$javaVersion — AGP 8.9 requires 17+",
        )

        val sdkInstalled = com.magec.cli.sdk.SdkManager.isInstalled
        val sdkPath = com.magec.cli.sdk.SdkManager.sdkRoot.absolutePath
        check(sdkInstalled, "Android SDK", if (sdkInstalled) sdkPath else "not installed → run with --fix")

        if (sdkInstalled) {
            val sdkDir = com.magec.cli.sdk.SdkManager.sdkRoot
            check(File(sdkDir, "platform-tools").exists(), "platform-tools", "found")
            val platforms = File(sdkDir, "platforms").listFiles()?.filter { it.name.startsWith("android-") }
            check(!platforms.isNullOrEmpty(), "platforms", platforms?.lastOrNull()?.name ?: "none")
            val cmdlineTools = File(sdkDir, "cmdline-tools")
                .listFiles()?.firstOrNull { File(it, "bin/sdkmanager").exists() }
            check(
                cmdlineTools != null,
                "cmdline-tools",
                cmdlineTools?.name ?: "missing → run with --fix",
            )
            val licenses = File(sdkDir, "licenses").listFiles()?.filter { it.isFile }
            val licenseOk = !licenses.isNullOrEmpty()
            check(
                licenseOk,
                "SDK licenses",
                if (licenseOk) "${licenses!!.size} accepted" else "not accepted → run with --fix",
            )
        }

        // First build pulls the AGP/Gradle/Kotlin dependency graph: give it room.
        val freeGb = File(".").usableSpace / (1024.0 * 1024.0 * 1024.0)
        val diskOk = freeGb >= 2.0
        check(
            diskOk,
            "disk space",
            "%.1f GB free%s".format(java.util.Locale.US, freeGb, if (diskOk) "" else " — builds need ≥ 2 GB"),
        )

        val adbFile = File(adbPath())
        val adbOk = adbFile.exists() || runCatching {
            ProcessBuilder(adbPath(), "version").start().waitFor() == 0
        }.getOrDefault(false)
        check(adbOk, "adb", if (adbOk) adbPath() else "not found in PATH or ~/.magec/android-sdk")

        // Bundle de runtime: el modo copia compila estas fuentes. Si están
        // desincronizadas con el CLI, la app generada compila contra código
        // viejo (p. ej. sin PluginScreenRoute), así que se informa aquí.
        val bundle = com.magec.cli.sdk.BundleInstaller
        check(
            bundle.isUpToDate,
            "runtime bundle",
            when {
                bundle.isUpToDate -> "${bundle.runtimeVersion} en ${bundle.runtimeRoot.absolutePath}"
                bundle.installedRuntimeVersion != null ->
                    "obsoleto (${bundle.installedRuntimeVersion} ≠ ${bundle.runtimeVersion}) → magec doctor --fix"
                bundle.isInstalled ->
                    "instalación antigua sin marcador de versión → magec doctor --fix"
                else -> "no instalado → magec doctor --fix"
            },
        )

        // Network: package downloads and Gradle need Google/Gradle endpoints.
        val networkOk = runCatching {
            val sock = javax.net.SocketFactory.getDefault().createSocket()
            sock.use {
                it.connect(java.net.InetSocketAddress("dl.google.com", 443), 2500)
            }
            true
        }.getOrDefault(false)
        check(networkOk, "network", if (networkOk) "reachable (dl.google.com:443)" else "unreachable — first builds and SDK installs will fail")

        if (adbOk) {
            val devices = runCatching {
                ProcessBuilder(adbPath(), "devices").start().inputStream
                    .bufferedReader().readLines()
                    .drop(1)
                    .filter { it.isNotBlank() && !it.startsWith("*") }
                    .map { it.substringBefore("\t") }
            }.getOrDefault(emptyList())
            check(
                devices.isNotEmpty(),
                "device/emulator",
                if (devices.isNotEmpty()) devices.joinToString(", ") else "none connected (needed for 'magec run')",
            )
        }

        val artifactOn = com.magec.cli.CodegenPipeline.runtimeArtifactInstalled()
        check(
            true,
            "runtime AAR (mavenLocal)",
            if (artifactOn) "com.magec:magec-runtime-android:${com.magec.codegen.core.CodegenUtils.PLATFORM_VERSION} — builds consume the artifact"
            else "not published → generated apps bundle runtime sources (publish with: ANDROID_HOME=<sdk> ./gradlew :runtime:magec-runtime-android:publishToMavenLocal)",
        )

        val (appYamlOk, appYamlDetail) = checkAppYaml(File("app.yaml"))
        check(appYamlOk, "app.yaml", appYamlDetail)

        emit("")
        if (fix) {
            if (!com.magec.cli.sdk.BundleInstaller.isUpToDate) {
                emit("Installing Magec runtime bundle...")
                if (com.magec.cli.sdk.BundleInstaller.ensureInstalled()) {
                    emit("[✓] Runtime + wrapper installed at ~/.magec/")
                } else {
                    emit("[!] Bundle install failed")
                }
            }
            if (!sdkInstalled) {
                emit("Installing Android SDK...")
                val result = com.magec.cli.sdk.SdkManager.ensureSdk()
                when (result) {
                    is com.magec.cli.sdk.SdkResult.Success -> emit("[✓] SDK installed at ${result.sdkPath}")
                    is com.magec.cli.sdk.SdkResult.Error -> emit("[!] ${result.message}")
                }
            }
        }
    }

    private fun check(ok: Boolean, label: String, detail: String) {
        val icon = if (ok) "[✓]" else "[!]"
        emit("$icon $label — $detail")
    }
}


/**
 * Vuelca un fallo de build sin ocultar la causa (B6): primero las líneas
 * accionables; si el filtro queda vacío (errores de resolución de AAR,
 * manifest-merger, sdkmanager… sin `e: file:///...`), las últimas líneas del
 * transcript. `MAGEC_DEBUG=1` vuelca todo.
 */
private fun echoBuildFailure(output: String) {
    if (System.getenv("MAGEC_DEBUG") != null || CliOutput.verbose) {
        System.err.println(output)
        return
    }
    val actionable = output.lines().filter {
        it.contains("e: ") || it.contains("error:") || it.contains("FAILURE:") ||
            it.contains("Caused by:") || it.contains("Could not ")
    }
    val tail = actionable.takeLast(40).ifEmpty { output.lines().takeLast(40) }
    if (tail.isNotEmpty()) {
        System.err.println(tail.joinToString("\n"))
        System.err.println("(set MAGEC_DEBUG=1 for the full build output)")
    }
}

/** Prints app.yaml validation errors (syntax + semantics) to stderr. */
private fun reportCodegenErrors(errors: List<com.magec.dsl.parser.ValidationError>) {
    emit("ERRORS:", err = true)
    for (error in errors) {
        emit("  ${error.path}: ${error.message}", err = true)
        error.suggestion?.let { emit("  Suggestion: $it", err = true) }
    }
}

/**
 * Reports a failed Gradle build: maps compiler errors back to app.yaml lines,
 * or dumps the transcript when nothing maps. Shared by `run` and `build`.
 */
private fun reportBuildFailure(output: String, spec: com.magec.dsl.model.AppSpec) {
    val mapped = ErrorMapper(File("."), spec).mapBuildErrors(output)
    if (mapped.isNotEmpty()) {
        emit("")
        emit("Mapped to app.yaml:", err = true)
        for (e in mapped) {
            emit("  app.yaml:${e.yamlLine}: ${e.message}", err = true)
            e.suggestion?.let { emit("    → $it", err = true) }
        }
    } else {
        echoBuildFailure(output)
    }
}

/**
 * Prints the timeout notice and the transcript tail when a Gradle run was
 * killed by the [com.magec.cli.sdk.GradleRunner] watchdog. Returns whether it
 * timed out, so the caller can fail with its own message.
 */
private fun reportTimeout(gradle: com.magec.cli.sdk.GradleRunner.Result): Boolean {
    if (!gradle.timedOut) return false
    emit(
        "Build timed out after ${com.magec.cli.sdk.GradleRunner.timeoutSeconds}s and was terminated " +
            "(set MAGEC_BUILD_TIMEOUT to change, 0 disables)",
        err = true,
    )
    echoBuildFailure(gradle.output)
    return true
}

class RunCommand : MagecSubcommand(name = "run") {
    val env by option("--env", help = "Environment (dev, staging, prod)").default("dev")
    val watch by option("-w", "--watch", help = "Watch app.yaml and rebuild on changes").flag()
    val noCodegenCache by option("--no-codegen-cache", help = "Regenerate all sources even if app.yaml is unchanged").flag()

    override fun runCommand() {
        emit("magec run --env $env${if (watch) " --watch" else ""}${if (noCodegenCache) " --no-codegen-cache" else ""}")
        emit("")

        emit("[1/5] Ensuring runtime bundle + SDK...")
        com.magec.cli.sdk.BundleInstaller.ensureInstalled()
        val sdkResult = com.magec.cli.sdk.SdkManager.ensureSdk()
        when (sdkResult) {
            is com.magec.cli.sdk.SdkResult.Success -> emit("  ✓ SDK at ${sdkResult.sdkPath}")
            is com.magec.cli.sdk.SdkResult.Error -> fail(sdkResult.message)
        }

        if (!runCycle()) fail("magec run failed.")

        if (watch) {
            emit("")
            emit("Watching app.yaml for changes... (Ctrl+C to stop)")
            watchAndRebuild()
        }
    }

    private fun runCycle(): Boolean {
        emit("[2/5] Parsing app.yaml + codegen...")
        val pipeline = CodegenPipeline(File("."), env, forceRegenerate = noCodegenCache)
        val result = pipeline.execute()

        if (!result.success) {
            reportCodegenErrors(result.errors)
            return false
        }

        val spec = result.spec!!
        emit("  ✓ ${spec.entities.size} entities, ${spec.screens.size} screens, ${result.generatedFiles.size} files")

        emit("[3/5] Building APK...")
        val genDir = File(GENERATED_DIR)
        val envVars = com.magec.cli.sdk.SdkManager.gradleEnvironment()
        val gradle = com.magec.cli.sdk.GradleRunner.run(
            "assembleDebug",
            projectDir = genDir,
            env = envVars,
            onLine = { line -> if (CliOutput.verbose || com.magec.cli.sdk.GradleRunner.PROGRESS_FILTER(line)) emit("  $line") },
        )
        val output = gradle.output
        val exitCode = gradle.exitCode
        if (reportTimeout(gradle)) return false
        if (exitCode != 0) {
            emit("Build failed with exit code $exitCode", err = true)
            reportBuildFailure(output, spec)
            return false
        }

        emit("[4/5] Installing APK...")
        val apkPath = "$GENERATED_DIR/app/build/outputs/apk/debug/app-debug.apk"
        val installExit = ProcessBuilder(adbPath(), "install", "-r", apkPath)
            .inheritIO()
            .start()
            .waitFor()
        if (installExit != 0) {
            fail("'adb install' failed with exit code $installExit — is a device connected?", code = 3)
        }

        emit("[5/5] Launching app...")
        val launchExit = ProcessBuilder(
            adbPath(), "shell", "am", "start",
            "-n", "${spec.app.id}/.generated.MainActivity"
        ).inheritIO().start().waitFor()
        if (launchExit != 0) {
            emit("  ! Could not launch activity (exit $launchExit). The app is installed.", err = true)
        }

        emit("")
        emit("App running. Use 'magec logs' to stream logcat.")
        return true
    }

    private fun watchAndRebuild() {
        val appYaml = File("app.yaml").toPath()
        val dir = appYaml.parent ?: java.nio.file.Path.of(".")
        val watchService = java.nio.file.FileSystems.getDefault().newWatchService()
        java.nio.file.Path.of(dir.toString()).register(
            watchService,
            java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY,
        )

        var lastModified = File("app.yaml").lastModified()

        while (true) {
            val key = try {
                watchService.take()
            } catch (e: java.nio.file.ClosedWatchServiceException) {
                emit("Watch stopped.")
                return
            } catch (e: InterruptedException) {
                return
            }
            for (event in key.pollEvents()) {
                val changed = event.context() as? java.nio.file.Path ?: continue
                if (changed.toString() == "app.yaml") {
                    val currentModified = File("app.yaml").lastModified()
                    if (currentModified != lastModified) {
                        lastModified = currentModified
                        Thread.sleep(300)
                        emit("")
                        emit("── app.yaml changed, rebuilding... ──")
                        emit("")
                        if (runCycle()) {
                            emit("── rebuild OK, watching for changes ──")
                        } else {
                            emit("── rebuild FAILED — fix app.yaml; watching for changes ──", err = true)
                        }
                    }
                }
            }
            key.reset()
        }
    }
}

class BuildCommand : MagecSubcommand(name = "build") {
    val target by option("--target", help = "Target: debug, release, aab").default("debug")
    val env by option("--env", help = "Environment").default("dev")
    val noCodegenCache by option("--no-codegen-cache", help = "Regenerate all sources even if app.yaml is unchanged").flag()
    val noGradle by option("--no-gradle", help = "Codegen only: validate app.yaml, generate sources and exit (skips APK build)").flag()
    override fun runCommand() {
        emit("magec build $target --env $env")
        emit("")

        emit("[1/3] Ensuring runtime bundle + SDK...")
        // El modo copia resuelve las fuentes del runtime; sin el bundle
        // instalado (y sin checkout dev), el primer build fallaba buscando
        // ~/.magec/runtime. run ya lo hacía; build no.
        com.magec.cli.sdk.BundleInstaller.ensureInstalled()
        val sdkResult = com.magec.cli.sdk.SdkManager.ensureSdk()
        when (sdkResult) {
            is com.magec.cli.sdk.SdkResult.Success -> emit("  ✓ SDK ready")
            is com.magec.cli.sdk.SdkResult.Error -> fail(sdkResult.message)
        }

        val pipeline = CodegenPipeline(File("."), env, forceRegenerate = noCodegenCache)
        val result = pipeline.execute()

        if (!result.success) {
            reportCodegenErrors(result.errors)
            fail("app.yaml validation failed.")
        }

        val spec = result.spec!!
        if (result.codegenSkipped) {
            emit("  ✓ Codegen up-to-date (app.yaml unchanged; --no-codegen-cache to force)")
        } else {
            emit("  ✓ Codegen complete (${result.generatedFiles.size} files)")
        }
        debug("  output: ${File(GENERATED_DIR).absolutePath}")
        debug(
            "  runtime: " +
                if (CodegenPipeline.runtimeArtifactInstalled()) "mavenLocal AAR"
                else "bundled sources"
        )

        if (noGradle) {
            emit("  --no-gradle: skipping APK build (output in $GENERATED_DIR/)")
            return
        }

        emit("[2/3] Building $target...")
        val task = when (target) {
            "debug" -> "assembleDebug"
            "release" -> "assembleRelease"
            "aab" -> "bundleRelease"
            else -> fail("Unknown target: $target. Use: debug, release, aab", code = 2)
        }

        val genDir = File(GENERATED_DIR)
        val envVars = com.magec.cli.sdk.SdkManager.gradleEnvironment()
        val gradle = com.magec.cli.sdk.GradleRunner.run(
            task,
            projectDir = genDir,
            env = envVars,
            onLine = { line -> if (CliOutput.verbose || com.magec.cli.sdk.GradleRunner.PROGRESS_FILTER(line)) emit("  $line") },
        )
        val output = gradle.output
        val exitCode = gradle.exitCode
        if (reportTimeout(gradle)) fail("Build timed out.")
        if (exitCode != 0) {
            emit("Build failed with exit code $exitCode", err = true)
            reportBuildFailure(output, spec)
            fail("Build failed with exit code $exitCode.")
        }

        emit("[3/3] Done.")
        val outputPath = when (target) {
            "debug" -> "$GENERATED_DIR/app/build/outputs/apk/debug/app-debug.apk"
            "release" -> "$GENERATED_DIR/app/build/outputs/apk/release/app-release.apk"
            "aab" -> "$GENERATED_DIR/app/build/outputs/bundle/release/app-release.aab"
            else -> ""
        }
        emit("Output: $outputPath")
    }
}

class TestCommand : MagecSubcommand(name = "test") {
    val withInstrumented by option("--with-instrumented", help = "Include instrumented tests").flag()
    override fun runCommand() {
        emit("Running tests...")
        val tasks = mutableListOf("testDebugUnitTest")
        if (withInstrumented) tasks.add("connectedDebugAndroidTest")

        val gradlew = File("$GENERATED_DIR/gradlew")
        if (!gradlew.exists()) {
            fail("No $GENERATED_DIR/gradlew — run 'magec build debug' first.")
        }

        val sdkResult = com.magec.cli.sdk.SdkManager.ensureSdk()
        if (sdkResult is com.magec.cli.sdk.SdkResult.Error) fail(sdkResult.message)

        val result = com.magec.cli.sdk.GradleRunner.run(
            *tasks.toTypedArray(),
            projectDir = File(GENERATED_DIR),
            onLine = { line -> emit("  $line") },
        )
        if (result.timedOut) fail("Tests timed out after ${com.magec.cli.sdk.GradleRunner.timeoutSeconds}s.")
        if (!result.success) fail("Tests failed (exit code ${result.exitCode}).")
    }
}

class PreviewCommand : MagecSubcommand(name = "preview") {
    override fun runCommand() {
        emit("Generating Paparazzi screenshots...")
        val gradlew = File("$GENERATED_DIR/gradlew")
        if (!gradlew.exists()) {
            fail("No $GENERATED_DIR/gradlew — run 'magec build debug' first.")
        }

        val sdkResult = com.magec.cli.sdk.SdkManager.ensureSdk()
        if (sdkResult is com.magec.cli.sdk.SdkResult.Error) fail(sdkResult.message)

        val pb = ProcessBuilder("./gradlew", "recordPaparazziDebug")
            .directory(File(GENERATED_DIR))
            .inheritIO()
        pb.environment().putAll(com.magec.cli.sdk.SdkManager.gradleEnvironment())
        val exitCode = pb.start().waitFor()
        if (exitCode != 0) fail("Screenshot recording failed (exit code $exitCode).")
    }
}

class LogsCommand : MagecSubcommand(name = "logs") {
    override fun runCommand() {
        val appYaml = File("app.yaml")
        if (!appYaml.exists()) fail("app.yaml not found.")

        val appId = com.magec.dsl.parser.AppSpecParser()
            .parseAndValidate(appYaml.readText())
            .getOrNull()?.first?.app?.id
            ?: fail("Could not parse app id from app.yaml.")

        // Resolve the PID explicitly: ProcessBuilder does not run a shell, so
        // $(...) substitution would be passed through literally.
        val pid = ProcessBuilder(adbPath(), "shell", "pidof", appId)
            .redirectErrorStream(true)
            .start()
            .inputStream.bufferedReader().readText().trim()

        if (pid.isEmpty()) {
            fail("App '$appId' is not running on any connected device.", code = 3)
        }

        ProcessBuilder(adbPath(), "logcat", "--pid=$pid")
            .inheritIO()
            .start()
            .waitFor()
    }
}

class DashboardCommand : MagecSubcommand(name = "dashboard") {
    override fun runCommand() {
        fail("dashboard is not implemented yet in this build.", code = 2)
    }
}

class CleanCommand : MagecSubcommand(name = "clean") {
    override fun runCommand() {
        val genDir = File(GENERATED_DIR)
        if (genDir.exists()) {
            genDir.deleteRecursively()
            emit("Cleaned $GENERATED_DIR/")
        } else {
            emit("Nothing to clean.")
        }
    }
}

class PluginCommand : MagecSubcommand(name = "plugin") {
    override fun runCommand() = Unit
}

class PluginCreateCommand : MagecSubcommand(name = "create") {
    val name by argument(help = "Plugin name")
    override fun runCommand() {
        val dir = File("plugins/$name")
        dir.mkdirs()
        File(dir, "plugin.yaml").writeText(
            """
            |plugin:
            |  id: magec-$name
            |  name: ${name.replaceFirstChar { it.uppercase() }}
            |  version: 1.0.0
            |  description: TODO
            |  author: TODO
            |  license: Apache-2.0
            |
            |trust:
            |  level: custom
            |  signatureVerified: false
            |
            |capabilities:
            |  network: false
            |  fileSystem: false
            |  location: false
            |  background: false
            |
            |platform:
            |  android:
            |    minSdk: 26
            |    permissions: []
            |    features: []
            |    dependencies: []
            |
            |actions: {}
            |components: {}
            """.trimMargin()
        )
        emit("Created plugin scaffold at plugins/$name/")
    }
}

class PluginPublishCommand : MagecSubcommand(name = "publish") {
    override fun runCommand() {
        fail("plugin publish is not implemented yet — no registry client in this build.", code = 2)
    }
}

class PluginAuditCommand : MagecSubcommand(name = "audit") {
    override fun runCommand() {
        val lockFile = File("plugins.lock.yaml")
        if (!lockFile.exists()) {
            emit("No plugins.lock.yaml found. No plugins to audit.")
            return
        }
        fail(
            "plugin audit is not implemented yet — plugins.lock.yaml was NOT verified.",
            code = 2,
        )
    }
}

class TranslateCommand : MagecSubcommand(name = "translate") {
    val locale by argument(help = "Target locale (e.g. es, fr, de, ar, hi)")
    val validate by option("--validate", help = "Only validate manifest completeness").flag()

    override fun runCommand() {
        val appYaml = File("app.yaml")
        if (!appYaml.exists()) {
            fail("app.yaml not found.")
        }

        val manifestFile = File("$GENERATED_DIR/app/src/main/res/translations/manifest.json")
        if (!manifestFile.exists()) {
            fail("Translation manifest not found. Run 'magec build' first to generate it.")
        }

        val manifest = kotlinx.serialization.json.Json.parseToJsonElement(manifestFile.readText())
            .jsonObject
        val translations = manifest["translations"]?.jsonObject
            ?: fail("Invalid manifest: no translations section.")

        val keyCount = translations.size
        emit("Translation manifest: $keyCount keys")

        if (validate) {
            validateManifest(translations)
            return
        }

        val targetFile = File("$GENERATED_DIR/app/src/main/res/translations/$locale.json")
        if (targetFile.exists()) {
            val existing = kotlinx.serialization.json.Json.parseToJsonElement(targetFile.readText()).jsonObject
            val existingTranslations = existing["translations"]?.jsonObject
            val existingCount = existingTranslations?.size ?: 0
            emit("Existing $locale translation: $existingCount/$keyCount keys")
            val missing = keyCount - existingCount
            if (missing == 0) {
                emit("  ✓ Translation complete for locale '$locale'")
            } else {
                emit("  ! $missing keys missing for locale '$locale'")
            }
            return
        }

        emit("Generating translation scaffold for locale '$locale'...")
        val scaffold = buildTranslationScaffold(locale, translations)
        targetFile.parentFile.mkdirs()
        targetFile.writeText(scaffold)
        emit("  Created: ${targetFile.path}")
        emit("  Keys: $keyCount")
        emit("")
        emit("Next steps:")
        emit("  1. Translate values in ${targetFile.path}")
        emit("  2. Copy to values-$locale/strings.xml for Android resource fallback")
        emit("  3. Check completeness with: magec translate $locale --validate")
    }

    private fun validateManifest(translations: kotlinx.serialization.json.JsonObject) {
        var issues = 0
        for ((key, value) in translations) {
            val obj = value.jsonObject
            val ctx = obj["context"]?.jsonPrimitive?.content
            val tone = obj["tone"]?.jsonPrimitive?.content
            val audience = obj["audience"]?.jsonPrimitive?.content
            val provenance = obj["provenance"]?.jsonPrimitive?.content

            if (ctx == null) { emit("  ! $key: missing context"); issues++ }
            if (tone == null) { emit("  ! $key: missing tone"); issues++ }
            if (audience == null) { emit("  ! $key: missing audience"); issues++ }
            if (provenance == null) { emit("  ! $key: missing provenance"); issues++ }

            val isPlural = obj["plural"]?.jsonPrimitive?.content == "true"
            if (isPlural) {
                val variants = obj["variants"]?.jsonObject
                val required = listOf("zero", "one", "two", "few", "many", "other")
                for (cat in required) {
                    if (variants?.get(cat) == null) {
                        emit("  ! $key: missing plural category '$cat'")
                        issues++
                    }
                }
            }
        }

        if (issues == 0) {
            emit("  ✓ Manifest valid: ${translations.size} keys, all with context/tone/audience/provenance")
        } else {
            fail("$issues manifest issues found", code = 1)
        }
    }

    private fun buildTranslationScaffold(locale: String, translations: kotlinx.serialization.json.JsonObject): String {
        val sb = StringBuilder()
        sb.appendLine("{")
        sb.appendLine("  \"version\": \"1.0.0\",")
        sb.appendLine("  \"locale\": \"$locale\",")
        sb.appendLine("  \"fallback\": \"en\",")
        sb.appendLine("  \"metadata\": {")
        sb.appendLine("    \"provenance\": \"pending\",")
        sb.appendLine("    \"translator\": \"\",")
        sb.appendLine("    \"revised\": \"\"")
        sb.appendLine("  },")
        sb.appendLine("  \"translations\": {")

        val entries = translations.entries.toList()
        for ((i, entry) in entries.withIndex()) {
            val key = entry.key
            val obj = entry.value.jsonObject
            val isPlural = obj["plural"]?.jsonPrimitive?.content == "true"
            val comma = if (i < entries.size - 1) "," else ""

            if (isPlural) {
                val variants = obj["variants"]?.jsonObject
                sb.appendLine("    \"$key\": {")
                if (variants != null) {
                    val cats = variants.entries.toList()
                    for ((j, cat) in cats.withIndex()) {
                        val catComma = if (j < cats.size - 1) "," else ""
                        sb.appendLine("      \"${cat.key}\": \"TODO: ${cat.value.jsonPrimitive.content}\"$catComma")
                    }
                }
                sb.appendLine("    }$comma")
            } else {
                val value = obj["value"]?.jsonPrimitive?.content ?: ""
                sb.appendLine("    \"$key\": \"TODO: $value\"$comma")
            }
        }

        sb.appendLine("  }")
        sb.appendLine("}")
        return sb.toString()
    }
}

fun main(args: Array<String>) {
    try {
        runCli(args)
    } catch (e: Exception) {
        // CliktError is already handled inside Clikt's main(); anything
        // reaching here is an unexpected failure (IO, network, bugs) —
        // report it cleanly instead of leaking a raw stack trace.
        System.err.println("magec: unexpected error: ${e.message ?: e.javaClass.simpleName}")
        if (System.getenv("MAGEC_DEBUG") != null || CliOutput.verbose) {
            e.printStackTrace()
        } else {
            System.err.println("(set MAGEC_DEBUG=1 or pass --verbose for the full stack trace)")
        }
        kotlin.system.exitProcess(1)
    }
}

private fun runCli(args: Array<String>) {
    MagecCli()
        .subcommands(
            InitCommand(),
            CreateCommand(),
            DoctorCommand(),
            RunCommand(),
            BuildCommand(),
            TestCommand(),
            PreviewCommand(),
            LogsCommand(),
            DashboardCommand(),
            CleanCommand(),
            TranslateCommand(),
            PluginCommand().subcommands(
                PluginCreateCommand(),
                PluginPublishCommand(),
                PluginAuditCommand(),
            ),
        )
        .main(args)
}