package com.magec.runtime.miniapp

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Manifest of a mini-app (manifest.json inside the package).
 */
@Serializable
data class MiniAppManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val icon: String? = null,
    val author: String? = null,
    val category: String? = null,
    val tags: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val screens: List<String> = emptyList(),
    /** Host capabilities the mini-app needs (`openai`, `canvas`...). */
    val uses: List<String> = emptyList(),
    val minAppVersion: String = "1.0.0",
    val targetAppVersion: String = "1.0.0",
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses a manifest.json; throws [MiniAppException] when invalid. */
        fun parse(text: String): MiniAppManifest {
            return try {
                json.decodeFromString(serializer(), text)
            } catch (e: Exception) {
                throw MiniAppException("Invalid manifest.json: ${e.message}")
            }
        }
    }
}

/** Errors of the mini-app life cycle. */
class MiniAppException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Life-cycle manager of mini-apps: download, verification,
 * installation and uninstallation.
 *
 * The package is a ZIP with `manifest.json` at the root and the screens
 * in `screens/`. Verification is double (hash + ECDSA signature) before
 * of touching disk. ZIP entries are sanitized against Zip Slip.
 */
class MiniAppManager(
    private val registry: MiniAppRegistry,
    private val verifier: MiniAppVerifier,
    /** Installation root directory (e.g. filesDir/miniapps/installed). */
    private val installRoot: java.io.File,
    /** Injectable downloader: URL -> package bytes. */
    private val downloader: suspend (url: String) -> ByteArray,
    /**
     * Capabilities (plugins) compiled into the host, e.g.
     * `{ pluginRegistry.registeredIds() }`. A mini-app asking for more is not
     * installed: honest error, never a broken screen at runtime.
     */
    private val availablePlugins: () -> Set<String>,
    /**
     * Host streaming events, e.g.
     * `{ pluginRegistry.registeredEvents() }`. Las suscripciones `events:`
     * are validated against this set at installation.
     */
    private val availableEvents: () -> Set<String> = { emptySet() },
    /**
     * Embeddable host components (id -> props), e.g.
     * `{ pluginRegistry.registeredComponentProps() }`. `fields:` with
     * `component:` are validated against this map at installation.
     */
    private val availableComponents: () -> Map<String, List<String>> = { emptyMap() },
    /**
     * Dangerous permissions the host declares in its manifest, e.g.
     * reading its own PackageManager. The `requestPermission` buttons
     * are validated against this set at installation (without a declaration the
     * system dialog would never appear).
     */
    private val availablePermissions: () -> Set<String> = { emptySet() },
    /**
     * Invoked after installing or uninstalling (id). The DI wires it to
     * `MiniAppInterpreter::clearCache` so cached screens do not
     * go stale after a reinstall/uninstall.
     */
    private val onInstalled: (String) -> Unit = {},
) {

    /** Checks whether a mini-app is installed on disk and registered. */
    fun isInstalled(miniAppId: String): Boolean =
        registry.isInstalled(miniAppId) && installedDir(miniAppId).exists()

    /**
     * Downloads, verifies and installs a mini-app.
     *
     * @throws MiniAppException when the download fails, the verification does
     *   not pass, the manifest is invalid or the ZIP contains unsafe paths.
     */
    suspend fun install(
        downloadUrl: String,
        expectedHash: String,
        signatureBase64: String,
        publicKeyPem: String,
    ): MiniApp {
        val packageBytes = try {
            downloader(downloadUrl)
        } catch (e: Exception) {
            throw MiniAppException("Download failed: ${e.message}", e)
        }

        // Unzip + verification (SHA-256 + ECDSA over the whole package) +
        // validation + writing are heavy IO/CPU: never on the calling
        // thread (the store UI invokes it from Main).
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (!verifier.verify(packageBytes, expectedHash, signatureBase64, publicKeyPem)) {
                throw MiniAppException("Verification failed for $downloadUrl")
            }
            installVerifiedPackage(packageBytes)
        }
    }

    /**
     * Installs an already-verified package (useful for tests or installation
     * from the local cache). It validates the manifest and the ZIP paths.
     *
     * Hace IO de disco de forma bloqueante: no llamar desde Main
     * (use [install] or an IO dispatcher).
     */
    fun installVerifiedPackage(packageBytes: ByteArray): MiniApp {
        val staging = java.io.File(installRoot, ".staging-${System.nanoTime()}")
        try {
            staging.mkdirs()
            unzipSafely(packageBytes, staging)

            val manifestFile = java.io.File(staging, "manifest.json")
            if (!manifestFile.exists()) {
                throw MiniAppException("Package missing manifest.json")
            }
            val manifest = MiniAppManifest.parse(manifestFile.readText())

            if (manifest.id.isBlank()) {
                throw MiniAppException("Manifest id must not be blank")
            }

            // The screens declared in the manifest or present in screens/
            val screensDir = java.io.File(staging, "screens")
            val screens = manifest.screens.ifEmpty {
                screensDir.listFiles()
                    ?.filter { it.isFile && it.extension == "yaml" }
                    ?.map { it.nameWithoutExtension }
                    ?.sorted()
                    ?: emptyList()
            }

            // Capabilities: `uses:` + plugins referenced by the screens
            // against the host's real plugins. Everything is validated against
            // `staging`: if anything fails, the previously installed version (if
            // (if any) stays intact - the good version is never lost to a
            // paquete malo.
            val parsedScreens = parseScreens(screensDir, screens)
            val referenced = MiniAppCapabilities.referencedPlugins(parsedScreens)
            val verdict = MiniAppCapabilities.verify(manifest.uses, referenced, availablePlugins())
            if (verdict.isFailure) {
                throw MiniAppException(verdict.exceptionOrNull()?.message ?: "Capacidades no compatibles")
            }
            val eventsVerdict = MiniAppCapabilities.verifyEvents(parsedScreens, availableEvents())
            if (eventsVerdict.isFailure) {
                throw MiniAppException(eventsVerdict.exceptionOrNull()?.message ?: "Eventos no válidos")
            }
            val componentsVerdict = MiniAppCapabilities.verifyComponents(parsedScreens, availableComponents())
            if (componentsVerdict.isFailure) {
                throw MiniAppException(componentsVerdict.exceptionOrNull()?.message ?: "Componentes no válidos")
            }
            val permissionsVerdict = MiniAppCapabilities.verifyPermissions(parsedScreens, availablePermissions())
            if (permissionsVerdict.isFailure) {
                throw MiniAppException(permissionsVerdict.exceptionOrNull()?.message ?: "Permisos no válidos")
            }
            val chooseVerdict = MiniAppCapabilities.verifyChoose(parsedScreens)
            if (chooseVerdict.isFailure) {
                throw MiniAppException(chooseVerdict.exceptionOrNull()?.message ?: "Diálogos de elección no válidos")
            }

            // All valid: destination replacement (atomic rename on the same
            // volume; copy as a cross-device fallback).
            val target = installedDir(manifest.id)
            if (target.exists()) {
                target.deleteRecursively()
            }
            target.parentFile?.mkdirs()
            if (!staging.renameTo(target)) {
                staging.copyRecursively(target, overwrite = true)
                staging.deleteRecursively()
            }

            val miniApp = MiniApp(
                id = manifest.id,
                name = manifest.name,
                version = manifest.version,
                description = manifest.description,
                icon = manifest.icon,
                author = manifest.author,
                category = manifest.category,
                tags = manifest.tags,
                minAppVersion = manifest.minAppVersion,
                targetAppVersion = manifest.targetAppVersion,
                size = packageBytes.size.toLong(),
                installedAt = System.currentTimeMillis(),
                isEnabled = true,
                screens = screens,
                uses = verdict.getOrThrow().sorted(),
            )
            registry.register(miniApp)
            onInstalled(manifest.id)
            return miniApp
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    /** Report of the installation of packages bundled in the APK. */
    data class BundledInstallReport(
        val installed: List<MiniApp> = emptyList(),
        /** Entries not installed, with the reason (they are never ignored). */
        val failures: List<String> = emptyList(),
    )

    /**
     * Installs packages bundled in the APK (trust: they travel signed inside
     * of the APK itself, they need no external hash). If the same
     * the same version, it is skipped. Failures are returned in the report.
     *
     * Does blocking disk IO: do not call from Main (the
     * generated startup invokes it on an IO scope).
     */
    fun installBundled(packages: List<BundledMiniApp>): BundledInstallReport {
        val installed = mutableListOf<MiniApp>()
        val failures = mutableListOf<String>()
        packages.forEach { pkg ->
            runCatching {
                val manifest = readManifest(pkg.bytes)
                val current = registry.get(manifest.id)
                if (current?.version == manifest.version) return@runCatching
                installed += installVerifiedPackage(pkg.bytes)
            }.onFailure { error ->
                failures += "${pkg.name}: ${error.message ?: error.javaClass.simpleName}"
            }
        }
        return BundledInstallReport(installed = installed, failures = failures)
    }

    /** Manifest of an in-memory package (without installing it). */
    fun readManifest(packageBytes: ByteArray): MiniAppManifest {
        java.util.zip.ZipInputStream(packageBytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "manifest.json") {
                    val text = zip.readBytes().toString(Charsets.UTF_8)
                    return MiniAppManifest.parse(text)
                }
                entry = zip.nextEntry
            }
        }
        throw MiniAppException("Package missing manifest.json")
    }

    /**
     * Parses the declared screens to verify capabilities. An invalid
     * YAML blocks the installation (better now than a broken screen).
     */
    private fun parseScreens(screensDir: java.io.File, screens: List<String>): Map<String, MiniAppScreen> {
        if (screens.isEmpty()) return emptyMap()
        val yaml = com.charleskorn.kaml.Yaml(
            configuration = com.charleskorn.kaml.YamlConfiguration(strictMode = false)
        )
        return screens.associateWith { screenId ->
            val file = java.io.File(screensDir, "$screenId.yaml")
            if (!file.exists()) {
                throw MiniAppException("Screen '$screenId' declared in manifest but not found in screens/")
            }
            try {
                yaml.decodeFromString(MiniAppScreen.serializer(), file.readText())
            } catch (e: Exception) {
                throw MiniAppException("Invalid screen YAML for '$screenId': ${e.message}", e)
            }
        }
    }

    /**
     * Uninstalls a mini-app: deletes the directory and deregisters it.
     * Returns `true` if there was something to uninstall.
     *
     * Hace IO de disco de forma bloqueante: no llamar desde Main.
     */
    fun uninstall(miniAppId: String): Boolean {
        val dir = installedDir(miniAppId)
        val existed = dir.exists()
        if (existed) dir.deleteRecursively()
        val registered = registry.isInstalled(miniAppId)
        registry.unregister(miniAppId)
        if (existed || registered) onInstalled(miniAppId)
        return existed || registered
    }

    /** Installation directory of a mini-app. */
    fun installedDir(miniAppId: String): java.io.File =
        java.io.File(installRoot, sanitizeSegment(miniAppId))

    /**
     * Extracts the ZIP rejecting entries with traversal (Zip Slip),
     * rutas absolutas o symlinks.
     */
    private fun unzipSafely(packageBytes: ByteArray, targetDir: java.io.File) {
        java.util.zip.ZipInputStream(packageBytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                validateEntryName(name)

                val outFile = java.io.File(targetDir, name)
                // Double-check: canonical path must stay under targetDir
                if (!outFile.canonicalPath.startsWith(targetDir.canonicalPath + java.io.File.separator)) {
                    throw MiniAppException("Zip entry escapes package root: $name")
                }

                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { out -> zip.copyTo(out) }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    private fun validateEntryName(name: String) {
        if (name.isBlank()) throw MiniAppException("Empty zip entry name")
        if (name.startsWith("/") || name.startsWith("\\")) {
            throw MiniAppException("Absolute zip entry path: $name")
        }
        if (java.io.File(name).isAbsolute) {
            throw MiniAppException("Absolute zip entry path: $name")
        }
        val segments = name.replace('\\', '/').split('/')
        if (segments.any { it == ".." }) {
            throw MiniAppException("Zip Slip attempt: $name")
        }
    }

    private fun sanitizeSegment(id: String): String =
        id.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
}
