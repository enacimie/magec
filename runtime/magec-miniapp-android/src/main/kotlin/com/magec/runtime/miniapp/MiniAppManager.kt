package com.magec.runtime.miniapp

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Manifiesto de una mini-app (manifest.json dentro del paquete).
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
    /** Capacidades del anfitrión que la mini-app necesita (`openai`, `canvas`…). */
    val uses: List<String> = emptyList(),
    val minAppVersion: String = "1.0.0",
    val targetAppVersion: String = "1.0.0",
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Parsea un manifest.json; lanza [MiniAppException] si es inválido. */
        fun parse(text: String): MiniAppManifest {
            return try {
                json.decodeFromString(serializer(), text)
            } catch (e: Exception) {
                throw MiniAppException("Invalid manifest.json: ${e.message}")
            }
        }
    }
}

/** Errores del ciclo de vida de mini-apps. */
class MiniAppException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Gestor del ciclo de vida de mini-apps: descarga, verificación,
 * instalación y desinstalación.
 *
 * El paquete es un ZIP con `manifest.json` en la raíz y las pantallas
 * en `screens/`. La verificación es doble (hash + firma ECDSA) antes
 * de tocar el disco. Las entradas del ZIP se sanean contra Zip Slip.
 */
class MiniAppManager(
    private val registry: MiniAppRegistry,
    private val verifier: MiniAppVerifier,
    /** Directorio raíz de instalación (p. ej. filesDir/miniapps/installed). */
    private val installRoot: java.io.File,
    /** Descargador inyectable: URL -> bytes del paquete. */
    private val downloader: suspend (url: String) -> ByteArray,
    /**
     * Capacidades (plugins) que el anfitrión tiene compiladas, p. ej.
     * `{ pluginRegistry.registeredIds() }`. Una mini-app que pida más no se
     * instala: error honesto, nunca una pantalla rota en runtime.
     */
    private val availablePlugins: () -> Set<String>,
    /**
     * Eventos en streaming del anfitrión, p. ej.
     * `{ pluginRegistry.registeredEvents() }`. Las suscripciones `events:`
     * se validan contra este conjunto en la instalación.
     */
    private val availableEvents: () -> Set<String> = { emptySet() },
    /**
     * Componentes embebibles del anfitrión (id → props), p. ej.
     * `{ pluginRegistry.registeredComponentProps() }`. Los `fields:` con
     * `component:` se validan contra este mapa en la instalación.
     */
    private val availableComponents: () -> Map<String, List<String>> = { emptyMap() },
    /**
     * Permisos peligrosos que el anfitrión declara en su manifiesto, p. ej.
     * leyendo su propio PackageManager. Los botones `requestPermission` se
     * validan contra este conjunto en la instalación (sin declaración el
     * diálogo del sistema nunca aparecería).
     */
    private val availablePermissions: () -> Set<String> = { emptySet() },
    /**
     * Se invoca tras instalar o desinstalar (id). El DI lo conecta con
     * `MiniAppInterpreter::clearCache` para que las pantallas cacheadas no
     * queden stale tras un reinstall/uninstall.
     */
    private val onInstalled: (String) -> Unit = {},
) {

    /** Verifica si una mini-app está instalada en disco y registrada. */
    fun isInstalled(miniAppId: String): Boolean =
        registry.isInstalled(miniAppId) && installedDir(miniAppId).exists()

    /**
     * Descarga, verifica e instala una mini-app.
     *
     * @throws MiniAppException si la descarga falla, la verificación no
     *   pasa, el manifest es inválido o el ZIP contiene rutas inseguras.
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

        // Unzip + verificación (SHA-256 + ECDSA sobre el paquete entero) +
        // validación + escritura son IO/CPU pesado: nunca en el hilo
        // llamante (la UI del store lo invoca desde Main).
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (!verifier.verify(packageBytes, expectedHash, signatureBase64, publicKeyPem)) {
                throw MiniAppException("Verification failed for $downloadUrl")
            }
            installVerifiedPackage(packageBytes)
        }
    }

    /**
     * Instala un paquete ya verificado (útil para tests o instalación
     * desde caché local). Valida el manifest y las rutas del ZIP.
     *
     * Hace IO de disco de forma bloqueante: no llamar desde Main
     * (usar [install] o un dispatcher IO).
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

            // Las pantallas declaradas en manifest o las presentes en screens/
            val screensDir = java.io.File(staging, "screens")
            val screens = manifest.screens.ifEmpty {
                screensDir.listFiles()
                    ?.filter { it.isFile && it.extension == "yaml" }
                    ?.map { it.nameWithoutExtension }
                    ?.sorted()
                    ?: emptyList()
            }

            // Capacidades: `uses:` + plugins referenciados por las pantallas
            // contra los plugins reales del anfitrión. Todo se valida contra
            // `staging`: si algo falla, la versión previamente instalada (si
            // la había) queda intacta — nunca se pierde lo bueno por un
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

            // Todo válido: reemplazo del destino (rename atómico en el mismo
            // volumen; copia como fallback cross-device).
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

    /** Informe de la instalación de paquetes empaquetados en el APK. */
    data class BundledInstallReport(
        val installed: List<MiniApp> = emptyList(),
        /** Entradas no instaladas, con el motivo (nunca se ignoran). */
        val failures: List<String> = emptyList(),
    )

    /**
     * Instala paquetes empaquetados en el APK (confianza: van firmados dentro
     * del propio APK, no necesitan hash externo). Si ya está instalada la
     * misma versión, se salta. Los fallos se devuelven en el informe.
     *
     * Hace IO de disco de forma bloqueante: no llamar desde Main (el
     * arranque generado lo invoca en un scope IO).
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

    /** Manifest de un paquete en memoria (sin instalarlo). */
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
     * Parsea las pantallas declaradas para verificar capacidades. Un YAML
     * inválido bloquea la instalación (mejor ahora que una pantalla rota).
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
     * Desinstala una mini-app: elimina el directorio y la desregistra.
     * Devuelve `true` si había algo que desinstalar.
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

    /** Directorio de instalación de una mini-app. */
    fun installedDir(miniAppId: String): java.io.File =
        java.io.File(installRoot, sanitizeSegment(miniAppId))

    /**
     * Descomprime el ZIP rechazando entradas con traversal (Zip Slip),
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
