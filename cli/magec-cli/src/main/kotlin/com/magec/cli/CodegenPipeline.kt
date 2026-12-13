package com.magec.cli

import com.magec.cli.sdk.SdkManager
import com.magec.codegen.core.CodegenUtils
import com.magec.codegen.app.AppGenerator
import com.magec.codegen.app.ResourceGenerator
import com.magec.codegen.app.RulesGenerator
import com.magec.codegen.app.TranslationManifestGenerator
import com.magec.codegen.entity.EntityGenerator
import com.magec.codegen.gradle.GradleGenerator
import com.magec.codegen.screen.ScreenGenerator
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.PluginCatalog
import com.magec.dsl.parser.AppSpecParser
import com.magec.dsl.parser.ValidationError
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

data class PipelineResult(
    val success: Boolean,
    val spec: AppSpec? = null,
    val errors: List<ValidationError> = emptyList(),
    val generatedFiles: List<Path> = emptyList(),
    val outputDir: Path? = null,
    /** True when the spec fingerprint matched and generation was skipped. */
    val codegenSkipped: Boolean = false,
)

class CodegenPipeline(
    private val projectDir: File,
    private val env: String = "dev",
    private val forceRegenerate: Boolean = false,
    /** Consume the runtime from mavenLocal instead of copied sources. */
    private val useRuntimeArtifact: Boolean = runtimeArtifactInstalled(),
) {

    private val appYamlFile = File(projectDir, "app.yaml")
    private val outputDir = File(projectDir, OUTPUT_DIR_NAME).toPath()

    fun execute(): PipelineResult {
        if (!appYamlFile.exists()) {
            return PipelineResult(
                success = false,
                errors = listOf(ValidationError("app.yaml not found", "app.yaml")),
            )
        }

        val miniAppRoutes = discoverMiniAppRoutes()
        val parseResult = AppSpecParser().parseAndValidate(appYamlFile.readText(), miniAppRoutes)

        val (spec, validationErrors) = parseResult.getOrElse { e ->
            return PipelineResult(
                success = false,
                errors = listOf(ValidationError(e.message ?: "Parse error", "app.yaml")),
            )
        }

        // Every semantic check in SemanticValidator prevents correct codegen
        // (uncompilable Kotlin, broken resources, dangling references), so
        // all validation errors are blocking — there is no warning tier.
        if (validationErrors.isNotEmpty()) {
            return PipelineResult(
                success = false,
                spec = spec,
                errors = validationErrors,
            )
        }

        // F6: los secretos se resuelven en build (.env.local o entorno);
        // un secreto declarado y no resuelto bloquea con la lista completa.
        val secretValues = com.magec.cli.sdk.EnvFile.resolve(projectDir, spec.secrets)
            .getOrElse { e ->
                return PipelineResult(
                    success = false,
                    spec = spec,
                    errors = listOf(
                        ValidationError(
                            e.message ?: "Secret resolution failed",
                            "app.yaml:secrets",
                        )
                    ),
                )
            }

        // Incremental: skip clean+regeneration when app.yaml (plus generator
        // versions) is unchanged since the last successful run. Gradle's own
        // up-to-date checks handle compile-level incrementality.
        if (!forceRegenerate && isUpToDate(spec, secretValues)) {
            return PipelineResult(
                success = true,
                spec = spec,
                errors = validationErrors,
                generatedFiles = emptyList(),
                outputDir = outputDir,
                codegenSkipped = true,
            )
        }

        cleanOutputDir()
        Files.createDirectories(outputDir)

        val generatedFiles = mutableListOf<Path>()

        try {
            generatedFiles.addAll(GradleGenerator(useRuntimeArtifact = useRuntimeArtifact).generate(spec, outputDir))
            generatedFiles.addAll(EntityGenerator().generate(spec, outputDir.resolve("app/src/main/java")))
            generatedFiles.addAll(ScreenGenerator().generate(spec, outputDir.resolve("app/src/main/java")))
            generatedFiles.addAll(AppGenerator(secrets = secretValues).generate(spec, outputDir.resolve("app/src/main/java")))
            generatedFiles.addAll(RulesGenerator().generate(spec, outputDir.resolve("app/src/main/java")))
            generatedFiles.addAll(ResourceGenerator().generate(spec, outputDir))
            generatedFiles.addAll(TranslationManifestGenerator().generate(spec, outputDir))
        } catch (e: Exception) {
            // Conservar la causa encadenada (y el stack con MAGEC_DEBUG): un
            // "Codegen failed" sin motivo no es accionable.
            val detail = buildString {
                append(e.message ?: "Codegen failed (${e.javaClass.simpleName})")
                val cause = e.cause
                if (cause != null && cause.message != null) {
                    append(" — cause: ${cause.message}")
                }
                if (System.getenv("MAGEC_DEBUG") != null) {
                    append("\n")
                    append(e.stackTraceToString())
                }
            }
            return PipelineResult(
                success = false,
                spec = spec,
                errors = listOf(
                    ValidationError(detail, "codegen"),
                ),
            )
        }

        generateManifest(spec)
        copyAssets(spec)
        if (!useRuntimeArtifact) {
            copyRuntimeSources(spec)
        }
        copyGradleWrapper()
        SdkManager.writeLocalProperties(outputDir.toFile())

        writeFingerprint(spec, secretValues)

        return PipelineResult(
            success = true,
            spec = spec,
            errors = validationErrors,
            generatedFiles = generatedFiles,
            outputDir = outputDir,
        )
    }

    private val fingerprintFile: File
        get() = File(outputDir.toFile(), ".magec-fingerprint")

    private fun currentFingerprint(spec: AppSpec, secretValues: Map<String, String>): String {
        val yaml = File(projectDir, "app.yaml").readText()
        // Include the CLI artifact itself so ANY generator change invalidates
        // the cache automatically (bit us during the dashboard-semantics fix).
        // The build mode (artifact vs copied sources) changes generated files,
        // so it must participate in the fingerprint too.
        // F6 (B1): los secretos resueltos también: rotar una key con el resto
        // still left a stale Secrets.kt in the APK with no warning.
        // B2: the consumed runtime (AARs or sources that will be copied) forms
        // part of the fingerprint: it was the root cause of the stale AARs/sources
        // stale ones that kept reappearing despite rebuilds.
        val secretDigest = secretDigest(secretValues)
        val runtimeDigest = runtimeConsumedDigest(spec)
        val payload = yaml + "\n" + useRuntimeArtifact + "\n" + CodegenUtils.fileHeader().trim() + "\n" +
            cliArtifactDigest() + "\n" + secretDigest + "\n" + runtimeDigest
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** SHA-256 de los secretos resueltos (nombres + valores), ordenado. */
    private fun secretDigest(secretValues: Map<String, String>): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        secretValues.entries.sortedBy { it.key }.forEach { (name, value) ->
            md.update(name.toByteArray())
            md.update(0)
            md.update(value.toByteArray())
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Digest of the runtime the generated app will consume:
     * - modo artefacto: SHA-256 de cada AAR (core + plugins declarados);
     *   un artefacto ausente también invalida.
     * - modo copia: hash de las fuentes resueltas con la misma precedencia
     *   que [copyModuleSources] (checkout dev → bundle del CLI → caché).
     */
    private fun runtimeConsumedDigest(spec: AppSpec): String {
        val modules = buildList {
            add(com.magec.dsl.model.PluginCatalog.CORE_MODULE)
            for (plugin in spec.plugins) {
                com.magec.dsl.model.PluginCatalog.find(plugin.id)?.let { add(it.modulePath) }
            }
        }.distinct()
        val artifacts = buildList {
            add(RUNTIME_ARTIFACT)
            for (plugin in spec.plugins) {
                com.magec.dsl.model.PluginCatalog.find(plugin.id)?.let { add(it.artifactId) }
            }
        }.distinct()

        val md = java.security.MessageDigest.getInstance("SHA-256")
        if (useRuntimeArtifact) {
            val repoRoot = File(System.getProperty("user.home"), ".m2/repository")
            for (artifact in artifacts) {
                val dir = File(repoRoot, RUNTIME_GROUP.replace('.', '/') + "/$artifact/$RUNTIME_VERSION")
                val aar = dir.listFiles()?.sortedBy { it.name }?.firstOrNull { it.name.endsWith(".aar") }
                if (aar == null) {
                    md.update("missing:$artifact".toByteArray())
                } else {
                    md.update(artifact.toByteArray())
                    md.update(aar.readBytes())
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        for (module in modules) {
            md.update(module.toByteArray())
            val devSource = findModuleSourceRoot(module, devRuntimeRoots())
            when {
                devSource != null -> md.update(treeDigest(devSource))
                else -> {
                    val bundled = com.magec.cli.sdk.BundleInstaller.bundledModuleDigest(module)
                    if (bundled != null) {
                        md.update(bundled.toByteArray())
                    } else {
                        val installed = findModuleSourceRoot(module, listOf(com.magec.cli.sdk.BundleInstaller.runtimeRoot))
                        if (installed != null) {
                            md.update(treeDigest(installed))
                        } else {
                            md.update("missing".toByteArray())
                        }
                    }
                }
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** SHA-256 of a sources tree's content (paths + bytes, ordered). */
    private fun treeDigest(root: File): ByteArray {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        root.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.relativeTo(root).path }
            .forEach { file ->
                md.update(file.relativeTo(root).path.toByteArray())
                md.update(file.readBytes())
            }
        return md.digest()
    }

    private fun isUpToDate(spec: AppSpec, secretValues: Map<String, String>): Boolean {
        if (!fingerprintFile.exists()) return false
        val recorded = runCatching { fingerprintFile.readText().trim() }.getOrNull() ?: return false
        if (recorded != currentFingerprint(spec, secretValues)) return false
        // Sanity: a wiped/partial output dir must not count as up-to-date.
        return File(outputDir.toFile(), "app/build.gradle.kts").exists()
    }

    private fun cliArtifactDigest(): String {
        val loc = runCatching {
            CodegenPipeline::class.java.protectionDomain?.codeSource?.location
        }.getOrNull() ?: return ""
        val f = runCatching { File(loc.toURI()) }.getOrNull() ?: return null ?: ""
        if (!f.isFile) return ""
        val d = java.security.MessageDigest.getInstance("SHA-256").digest(f.readBytes())
        return d.joinToString("") { "%02x".format(it) }
    }

    private fun writeFingerprint(spec: AppSpec, secretValues: Map<String, String>) {
        Files.createDirectories(outputDir)
        fingerprintFile.writeText(currentFingerprint(spec, secretValues))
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
            // Tokens `use:` → manifest permissions (single source: UseCatalog).
            for (token in spec.use) {
                addAll(com.magec.dsl.model.UseCatalog.permissionsFor(token))
            }
            // Permissions contributed by the declared plugins (e.g. the pedometer
            // of sensors needs ACTIVITY_RECOGNITION). They are declared only if
            // el plugin está en app.yaml.
            for (plugin in spec.plugins) {
                com.magec.dsl.model.PluginCatalog.find(plugin.id)?.permissions.orEmpty().forEach { add(it) }
            }
        }.distinct()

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
            appendLine("        android:name=\"${pkg}.generated.MagecApp\"")
            appendLine("        android:allowBackup=\"true\"")
            appendLine("        android:icon=\"@mipmap/ic_launcher\"")
            appendLine("        android:label=\"${xmlEscape(spec.app.name)}\"")
            appendLine("        android:supportsRtl=\"true\"")
            // Idioma por app (API 33+): el sistema lista los idiomas
            // configurados; el archivo se genera más abajo.
            if (spec.plugins.any { it.id == "i18n" }) {
                appendLine("        android:localeConfig=\"@xml/magec_locale_config\"")
            }
            appendLine("        android:theme=\"@style/Theme.Magec\">")
            appendLine()
            appendLine("        <activity")
            appendLine("            android:name=\"${pkg}.generated.MainActivity\"")
            appendLine("            android:exported=\"true\"")
            appendLine("            android:theme=\"@style/Theme.Magec\">")
            appendLine("            <intent-filter>")
            appendLine("                <action android:name=\"android.intent.action.MAIN\" />")
            appendLine("                <category android:name=\"android.intent.category.LAUNCHER\" />")
            appendLine("            </intent-filter>")
            // Deep links declarados en las rutas: magec://<appId>/<deepLink>.
            // Un solo intent-filter con todos los pathPrefix del mismo host.
            val deepLinks = spec.navigation?.routes.orEmpty().values
                .flatMap { it.deepLinks }
                .filter { it.isNotBlank() }
            if (deepLinks.isNotEmpty()) {
                appendLine("            <intent-filter>")
                appendLine("                <action android:name=\"android.intent.action.VIEW\" />")
                appendLine("                <category android:name=\"android.intent.category.DEFAULT\" />")
                appendLine("                <category android:name=\"android.intent.category.BROWSABLE\" />")
                appendLine("                <data android:scheme=\"magec\" android:host=\"${xmlEscape(pkg)}\" />")
                appendLine("            </intent-filter>")
            }
            appendLine("        </activity>")
            // Componentes declarados por plugins (receivers, providers…). En
            // copy mode module manifests are not copied, so
            // el catálogo es la fuente que funciona en ambos modos.
            for (plugin in spec.plugins) {
                val xml = com.magec.dsl.model.PluginCatalog.find(plugin.id)?.manifestXml ?: continue
                appendLine()
                xml.lines().forEach { line ->
                    if (line.isBlank()) appendLine() else appendLine("        $line")
                }
            }
            // T27: `file` fields open with ACTION_VIEW via FileProvider;
            // if no declared plugin already brought it, it is emitted here (without
            // duplicar autoridad: misma XML compartida del catálogo).
            val hasFileFields = spec.entities.values.any { e ->
                e.fields.values.any { it.type == FieldType.FILE }
            }
            if (hasFileFields && spec.plugins.none {
                    com.magec.dsl.model.PluginCatalog.find(it.id)?.manifestXml
                        ?.contains("FileProvider") == true
                }
            ) {
                appendLine()
                PluginCatalog.FILE_PROVIDER_XML.lines().forEach { line ->
                    if (line.isBlank()) appendLine() else appendLine("        $line")
                }
            }
            appendLine("    </application>")
            appendLine("</manifest>")
        }

        Files.writeString(manifestDir.resolve("AndroidManifest.xml"), manifest)
    }

    /**
     * Rutas de mini-apps empaquetadas (`<id>/<pantalla>`) que la app puede
     * declarar como destinos de `navigate`/tabs. Solo si la app declara la
     * capacidad `plugins: [miniapps]` (sin ella el NavGraph no registra los
     * composables and navigating would be a dead end). It reads the `manifest.json` of
     * every zip in `assets/miniapps/`, replicating the runtime semantics:
     * the manifest's `screens` or, when absent, the yaml files inside
     * `screens/`. Un zip ilegible no aporta rutas ni rompe el build (la
     * installation reports it honestly at startup).
     */
    private fun discoverMiniAppRoutes(): Set<String> {
        val preSpec = runCatching { AppSpecParser().parse(appYamlFile.readText()).getOrNull() }.getOrNull()
            ?: return emptySet()
        if (preSpec.plugins.none { it.id == "miniapps" }) return emptySet()
        val dir = File(projectDir, "assets/miniapps")
        if (!dir.isDirectory) return emptySet()
        val routes = mutableSetOf<String>()
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        dir.listFiles { f -> f.isFile && f.name.endsWith(".zip", ignoreCase = true) }
            ?.sortedBy { it.name }?.forEach { zipFile ->
                runCatching {
                    java.util.zip.ZipFile(zipFile).use { zip ->
                        val manifestEntry = zip.getEntry("manifest.json") ?: return@use
                        val manifest = json.parseToJsonElement(
                            zip.getInputStream(manifestEntry).bufferedReader().readText(),
                        ) as? kotlinx.serialization.json.JsonObject ?: return@use
                        val id = (manifest["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                            ?: return@use
                        val declared = (manifest["screens"] as? kotlinx.serialization.json.JsonArray)
                            ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
                            .orEmpty()
                        val screens = declared.ifEmpty {
                            zip.entries().asSequence()
                                .filter { !it.isDirectory && it.name.startsWith("screens/") && it.name.endsWith(".yaml") }
                                .map { it.name.removePrefix("screens/").removeSuffix(".yaml") }
                                .sorted()
                                .toList()
                        }
                        screens.forEach { screenId -> routes += "$id/$screenId" }
                    }
                }
            }
        return routes
    }

    private fun copyAssets(spec: AppSpec) {
        val assetsDir = File(projectDir, "assets")
        val resDir = outputDir.resolve("app/src/main/res")
        Files.createDirectories(resDir)

        // Recursos que referencian los manifiestos de plugins (el modo copia
        // does not copy modules' res/, so they are generated here when the
        // plugin está declarado; en modo artefacto también se necesitan).
        // T27: also when there are `file` fields (detail opens via the provider).
        if (spec.plugins.any { it.id == "file-storage" } ||
            spec.entities.values.any { e -> e.fields.values.any { it.type == FieldType.FILE } }
        ) {
            val xmlDir = resDir.resolve("xml")
            Files.createDirectories(xmlDir)
            val paths = buildString {
                appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
                appendLine("<paths>")
                appendLine("    <files-path name=\"magec_files\" path=\"magec_files/\" />")
                appendLine("    <files-path name=\"magec_form_media\" path=\"magec_form_media/\" />")
                appendLine("</paths>")
            }
            Files.writeString(xmlDir.resolve("magec_file_paths.xml"), paths)
        }
        val i18nPlugin = spec.plugins.firstOrNull { it.id == "i18n" }
        if (i18nPlugin != null) {
            val locales = i18nPlugin.config["languages"].orEmpty()
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val xmlDir = resDir.resolve("xml")
            Files.createDirectories(xmlDir)
            val localeConfig = buildString {
                appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
                appendLine("<locale-config xmlns:android=\"http://schemas.android.com/apk/res/android\">")
                locales.forEach { locale ->
                    // Defensa en profundidad: el validador DSL ya rechaza tags
                    // outside BCP-47; here the failure propagates instead of
                    // escribir XML arbitrario (P1).
                    require(LOCALE_TAG.matches(locale)) { "invalid locale tag written to manifest: '$locale'" }
                    appendLine("    <locale android:name=\"$locale\" />")
                }
                appendLine("</locale-config>")
            }
            Files.writeString(xmlDir.resolve("magec_locale_config.xml"), localeConfig)
        }

        // Mini-apps empaquetadas por el autor: assets/miniapps/*.zip viajan al
        // APK y se instalan al arrancar (solo si la app declara `miniapps`).
        val bundledMiniApps = File(assetsDir, "miniapps")
        if (spec.plugins.any { it.id == "miniapps" } && bundledMiniApps.isDirectory) {
            val targetDir = outputDir.resolve("app/src/main/assets/miniapps")
            Files.createDirectories(targetDir)
            bundledMiniApps.listFiles()
                ?.filter { it.isFile }
                ?.sortedBy { it.name }
                ?.forEach { file -> file.copyTo(targetDir.resolve(file.name).toFile(), overwrite = true) }
        }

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

    companion object {
        /** Generated Gradle project directory name (git-ignored by `magec init`). */
        const val OUTPUT_DIR_NAME = ".android-generated"

        private val LOCALE_TAG = Regex("^[a-zA-Z]{2,3}(-[A-Za-z0-9]{2,8})*$")

        private const val RUNTIME_GROUP = "com.magec"
        private const val RUNTIME_ARTIFACT = "magec-runtime-android"
        private const val RUNTIME_VERSION = CodegenUtils.PLATFORM_VERSION

        /** True when publishToMavenLocal has produced the runtime AAR. */
        fun runtimeArtifactInstalled(): Boolean {
            val dir = File(
                System.getProperty("user.home"),
                ".m2/repository/" + RUNTIME_GROUP.replace('.', '/') + "/" + RUNTIME_ARTIFACT + "/" + RUNTIME_VERSION,
            )
            return dir.listFiles()?.any { it.name.endsWith(".aar") } == true
        }
    }

    /**
     * Modo fuentes: copia al proyecto generado SOLO el runtime core y los
     * modules declared in `app.yaml` (factory plugins and capabilities).
     * Nothing undeclared reaches the compiled code.
     */
    private fun copyRuntimeSources(spec: AppSpec) {
        val targetDir = outputDir.resolve("magec-runtime/src/main/kotlin")
        val modules = buildList {
            add(com.magec.dsl.model.PluginCatalog.CORE_MODULE)
            for (plugin in spec.plugins) {
                com.magec.dsl.model.PluginCatalog.find(plugin.id)?.let { add(it.modulePath) }
            }
        }.distinct()

        for (module in modules) {
            Files.createDirectories(targetDir)
            copyModuleSources(module, targetDir)
        }

        val manifestTarget = outputDir.resolve("magec-runtime/src/main")
        Files.createDirectories(manifestTarget)
        val manifestContent = """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" />
"""
        Files.writeString(manifestTarget.resolve("AndroidManifest.xml"), manifestContent)
    }

    /**
     * Fuentes de un módulo en modo copia, por orden de confianza:
     * 1. checkout de desarrollo (`MAGEC_RUNTIME_DIR` o un `runtime/` hermano);
     * 2. the bundle embedded in this CLI, which is versioned with it;
     * 3. la caché instalada en `~/.magec/runtime` (último recurso).
     *
     * El bundle va antes que la caché: una caché antigua no puede ganar al
     * runtime of the CLI that is generating the code.
     */
    private fun copyModuleSources(module: String, targetDir: Path) {
        val devSource = findModuleSourceRoot(module, devRuntimeRoots())
        if (devSource != null) {
            devSource.copyRecursively(targetDir.toFile(), overwrite = true)
            return
        }
        if (com.magec.cli.sdk.BundleInstaller.extractBundledModule(module, targetDir.toFile())) return

        val installed = findModuleSourceRoot(module, listOf(com.magec.cli.sdk.BundleInstaller.runtimeRoot))
        if (installed != null) {
            installed.copyRecursively(targetDir.toFile(), overwrite = true)
            return
        }
        throw IllegalStateException(
            "Magec runtime module '$module' sources not found. " +
                "Set MAGEC_RUNTIME_DIR to a runtime/ checkout, publish the AARs to mavenLocal, " +
                "or reinstall the CLI so its bundled runtime is available."
        )
    }

    /**
     * Development roots of the `runtime/` tree (per-module layout):
     * monorepo y override por env. La caché instalada se trata aparte.
     */
    private fun devRuntimeRoots(): List<File> {
        val candidates = mutableListOf<File>()
        System.getenv("MAGEC_RUNTIME_DIR")?.let { envPath ->
            val env = File(envPath)
            // Accepts both the runtime/ root and the core module directory.
            if (env.name == com.magec.dsl.model.PluginCatalog.CORE_MODULE) {
                env.parentFile?.let { candidates.add(it) }
            }
            candidates.add(env)
        }
        candidates.add(File(projectDir, "../runtime"))
        candidates.add(File(projectDir, "../../runtime"))
        candidates.add(File(projectDir, "../../../runtime"))
        return candidates
    }

    /** Kotlin sources directory of the module under [roots], or null if absent. */
    private fun findModuleSourceRoot(modulePath: String, roots: List<File>): File? =
        roots
            .map { File(it, "$modulePath/src/main/kotlin") }
            .firstOrNull { it.isDirectory }

    /** Escapes a spec string for safe inclusion in XML attributes. */
    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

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
            com.magec.cli.sdk.BundleInstaller.wrapperJar,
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