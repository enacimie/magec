package com.magec.runtime.miniapp

import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Path
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Tests del gestor de mini-apps.
 *
 * Construye paquetes ZIP reales en memoria, los firma con una clave
 * P-256 real y verifica el ciclo completo: verificación → instalación →
 * desinstalación, con casos hostiles (Zip Slip, hash roto, manifest malo).
 */
class MiniAppManagerTest {

    @TempDir
    lateinit var tempDir: Path

    private lateinit var registry: MiniAppRegistry
    private lateinit var verifier: MiniAppVerifier
    private lateinit var manager: MiniAppManager
    private lateinit var installRoot: File

    private lateinit var privateKey: java.security.PrivateKey
    private lateinit var publicKeyPem: String

    @BeforeEach
    fun setup() {
        registry = MiniAppRegistry(InMemoryMiniAppStorage())
        verifier = MiniAppVerifier()
        installRoot = File(tempDir.toFile(), "installed")

        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        val keyPair = generator.generateKeyPair()
        privateKey = keyPair.private
        publicKeyPem = buildString {
            append("-----BEGIN PUBLIC KEY-----\n")
            append(Base64.getEncoder().encodeToString(keyPair.public.encoded))
            append("\n-----END PUBLIC KEY-----")
        }

        manager = MiniAppManager(
            registry = registry,
            verifier = verifier,
            installRoot = installRoot,
            downloader = { url -> throw IllegalStateException("no download in this test: $url") },
            availablePlugins = { emptySet() },
        )
    }

    // ─── Helpers ────────────────────────────────────────────────────────────

    private fun zipOf(files: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun validManifest(
        id: String = "com.example.notes",
        screens: List<String> = listOf("home", "detail"),
    ) = """
        {
          "id": "$id",
          "name": "Notes",
          "version": "1.0.0",
          "description": "A notes mini app",
          "screens": [${screens.joinToString(",") { "\"$it\"" }}]
        }
    """.trimIndent()

    private fun validPackage(id: String = "com.example.notes"): ByteArray = zipOf(
        mapOf(
            "manifest.json" to validManifest(id),
            "screens/home.yaml" to "type: list",
            "screens/detail.yaml" to "type: detail",
        )
    )

    private fun sign(bytes: ByteArray): String {
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(bytes)
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    // ─── Install (verified package) ─────────────────────────────────────────

    @Test
    fun `install rejects a miniapp that needs capabilities the host lacks`() {
        val bytes = zipOf(
            mapOf(
                "manifest.json" to """
                    {"id":"com.example.ai","name":"IA","version":"1.0.0","uses":["openai"],
                     "screens":["home"]}
                """.trimIndent(),
                "screens/home.yaml" to "type: plugin\nplugin: openai\nscreen: chat",
            )
        )

        val error = assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(bytes)
        }
        assertTrue(error.message!!.contains("openai"), "got: ${error.message}")
        assertFalse(registry.isInstalled("com.example.ai"), "no debe registrarse")
        assertFalse(
            manager.installedDir("com.example.ai").exists(),
            "un intento fallido no deja instalación a medias",
        )
    }

    @Test
    fun `install accepts a miniapp whose capabilities are present and records uses`() {
        val host = MiniAppManager(
            registry = registry,
            verifier = verifier,
            installRoot = installRoot,
            downloader = { throw IllegalStateException("no download") },
            availablePlugins = { setOf("openai", "canvas") },
        )
        val bytes = zipOf(
            mapOf(
                "manifest.json" to """
                    {"id":"com.example.ai","name":"IA","version":"1.0.0","uses":["openai"],
                     "screens":["home"]}
                """.trimIndent(),
                "screens/home.yaml" to "type: plugin\nplugin: openai\nscreen: chat\nparams:\n  model: x",
            )
        )

        val miniApp = host.installVerifiedPackage(bytes)

        assertEquals(listOf("openai"), miniApp.uses)
        assertTrue(host.isInstalled("com.example.ai"))
    }

    @Test
    fun `screens referencing a plugin not declared in uses are rejected`() {
        val bytes = zipOf(
            mapOf(
                "manifest.json" to """
                    {"id":"com.example.draw","name":"Dibujo","version":"1.0.0","uses":[],
                     "screens":["home"]}
                """.trimIndent(),
                "screens/home.yaml" to "type: plugin\nplugin: canvas\nscreen: draw",
            )
        )

        val error = assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(bytes)
        }
        assertTrue(error.message!!.contains("uses"), "got: ${error.message}")
    }

    @Test
    fun `install rejects packages with broken screen yaml`() {
        val bytes = zipOf(
            mapOf(
                "manifest.json" to """{"id":"com.example.bad","name":"Bad","version":"1.0.0","screens":["home"]}""",
                "screens/home.yaml" to "type: esto-no-existe",
            )
        )

        val error = assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(bytes)
        }
        assertTrue(error.message!!.contains("home"), "got: ${error.message}")
        assertFalse(registry.isInstalled("com.example.bad"))
    }

    @Test
    fun `bundled install skips the same version and reports failures`() {
        val first = manager.installBundled(listOf(BundledMiniApp("notes.zip", validPackage())))
        assertEquals(1, first.installed.size)
        assertEquals(emptyList<String>(), first.failures)

        val again = manager.installBundled(listOf(BundledMiniApp("notes.zip", validPackage())))
        assertTrue(again.installed.isEmpty(), "misma versión: no se reinstala")
        assertEquals(emptyList<String>(), again.failures)

        val broken = manager.installBundled(listOf(BundledMiniApp("broken.zip", "no es un zip".toByteArray())))
        assertTrue(broken.installed.isEmpty())
        assertEquals(1, broken.failures.size)
        assertTrue(broken.failures.first().contains("broken.zip"), "got: ${broken.failures}")
    }

    @Test
    fun `install verified package registers miniapp and writes files`() {
        val miniApp = manager.installVerifiedPackage(validPackage())

        assertEquals("com.example.notes", miniApp.id)
        assertTrue(manager.isInstalled("com.example.notes"))
        assertTrue(File(manager.installedDir("com.example.notes"), "manifest.json").exists())
        assertTrue(File(manager.installedDir("com.example.notes"), "screens/home.yaml").exists())
    }

    @Test
    fun `install reads screens from manifest first`() {
        val miniApp = manager.installVerifiedPackage(validPackage())

        assertEquals(listOf("home", "detail"), miniApp.screens)
    }

    @Test
    fun `install discovers screens from directory when manifest omits them`() {
        val pkg = zipOf(
            mapOf(
                "manifest.json" to """{"id":"x","name":"X","version":"1.0.0"}""",
                "screens/b.yaml" to "type: list",
                "screens/a.yaml" to "type: list",
            )
        )

        val miniApp = manager.installVerifiedPackage(pkg)

        assertEquals(listOf("a", "b"), miniApp.screens)
    }

    @Test
    fun `install rejects package without manifest`() {
        val pkg = zipOf(mapOf("screens/home.yaml" to "type: list"))

        val error = assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(pkg)
        }
        assertTrue(error.message!!.contains("manifest.json"))
    }

    @Test
    fun `install rejects invalid manifest json`() {
        val pkg = zipOf(mapOf("manifest.json" to "{not json"))

        assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(pkg)
        }
    }

    @Test
    fun `install rejects blank manifest id`() {
        val pkg = zipOf(mapOf("manifest.json" to """{"id":"","name":"X","version":"1.0.0"}"""))

        assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(pkg)
        }
    }

    @Test
    fun `install rejects zip slip entries`() {
        val pkg = zipOf(
            mapOf(
                "manifest.json" to validManifest(),
                "../../evil.txt" to "pwned",
            )
        )

        val error = assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(pkg)
        }
        assertTrue(error.message!!.contains("Zip Slip"))
        assertFalse(File(tempDir.toFile(), "evil.txt").exists())
        assertFalse(File(tempDir.parent.toFile(), "evil.txt").exists())
    }

    @Test
    fun `install rejects absolute zip entries`() {
        val pkg = zipOf(
            mapOf(
                "manifest.json" to validManifest(),
                "/tmp/evil.txt" to "pwned",
            )
        )

        assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(pkg)
        }
    }

    @Test
    fun `reinstall replaces existing version`() {
        manager.installVerifiedPackage(validPackage())

        val updated = zipOf(
            mapOf(
                "manifest.json" to """
                    {"id":"com.example.notes","name":"Notes","version":"2.0.0","screens":["home"]}
                """.trimIndent(),
                "screens/home.yaml" to "type: list",
            )
        )
        val miniApp = manager.installVerifiedPackage(updated)

        assertEquals("2.0.0", miniApp.version)
        assertEquals("2.0.0", registry.get("com.example.notes")?.version)
        assertEquals(1, registry.getAll().size)
    }

    // ─── Install (with download + verification) ─────────────────────────────

    @Test
    fun `install downloads verifies and installs`() = runBlocking {
        val pkg = validPackage()
        val hash = verifier.calculateHash(pkg)
        val signature = sign(pkg)
        val downloading = MiniAppManager(
            registry, verifier, installRoot,
            downloader = { pkg },
            availablePlugins = { emptySet() },
        )

        val miniApp = downloading.install("https://store.example/notes.zip", hash, signature, publicKeyPem)

        assertEquals("com.example.notes", miniApp.id)
        assertTrue(manager.isInstalled("com.example.notes"))
    }

    @Test
    fun `install verifies and unpacks off the caller thread`() = runBlocking {
        val pkg = validPackage()
        val hash = verifier.calculateHash(pkg)
        val signature = sign(pkg)
        var callerThread: Thread? = null
        var workerThread: Thread? = null
        val downloading = MiniAppManager(
            registry, verifier, installRoot,
            downloader = { pkg },
            // availablePlugins corre dentro de installVerifiedPackage: si
            // el trabajo pesado escapara al hilo llamante, ambos hilos
            // would match and the test would fail.
            availablePlugins = { workerThread = Thread.currentThread(); emptySet() },
        )
        val caller = newSingleThreadContext("m1-caller")
        try {
            withContext(caller) {
                callerThread = Thread.currentThread()
                downloading.install("https://store.example/notes.zip", hash, signature, publicKeyPem)
            }
        } finally {
            caller.close()
        }
        assertTrue(
            workerThread != null && workerThread != callerThread,
            "verify+unpack must leave the caller thread (caller=$callerThread, worker=$workerThread)",
        )
    }

    @Test
    fun `install fails on hash mismatch`() = runBlocking {        val pkg = validPackage()
        val signature = sign(pkg)
        val downloading = MiniAppManager(
            registry, verifier, installRoot,
            downloader = { pkg },
            availablePlugins = { emptySet() },
        )

        assertThrows(MiniAppException::class.java) {
            runBlocking {
                downloading.install("https://store.example/notes.zip", "0".repeat(64), signature, publicKeyPem)
            }
        }
        assertFalse(registry.isInstalled("com.example.notes"))
    }

    @Test
    fun `install fails on bad signature`() = runBlocking {
        val pkg = validPackage()
        val hash = verifier.calculateHash(pkg)
        val downloading = MiniAppManager(
            registry, verifier, installRoot,
            downloader = { pkg },
            availablePlugins = { emptySet() },
        )

        assertThrows(MiniAppException::class.java) {
            runBlocking {
                downloading.install("https://store.example/notes.zip", hash, "invalid-signature", publicKeyPem)
            }
        }
    }

    @Test
    fun `install reports download failure`() {
        assertThrows(MiniAppException::class.java) {
            runBlocking {
                manager.install("https://store.example/notes.zip", "x", "y", publicKeyPem)
            }
        }
    }

    // ─── Uninstall ──────────────────────────────────────────────────────────

    @Test
    fun `uninstall removes files and registry entry`() {
        manager.installVerifiedPackage(validPackage())

        val removed = manager.uninstall("com.example.notes")

        assertTrue(removed)
        assertFalse(manager.isInstalled("com.example.notes"))
        assertFalse(installRoot.exists() && File(installRoot, "com.example.notes").exists())
    }

    @Test
    fun `uninstall unknown miniapp returns false`() {
        assertFalse(manager.uninstall("com.example.ghost"))
    }

    // ─── Eventos (F3) ───────────────────────────────────────────────────────

    private fun eventPackage(): ByteArray = zipOf(
        mapOf(
            "manifest.json" to """
                {"id":"com.example.events","name":"Eventos","version":"1.0.0","uses":["tts"],
                 "screens":["detail"]}
            """.trimIndent(),
            "screens/detail.yaml" to """
                type: detail
                entity: notes
                fields: [title]
                events:
                  - plugin: tts
                    event: done
                    onEvent:
                      - type: showSnackbar
                        message: "Terminó: ${"$"}{event.text}"
            """.trimIndent(),
        )
    )

    @Test
    fun `install rejects events the host does not expose`() {
        val error = assertThrows(MiniAppException::class.java) {
            // availableEvents por defecto: vacío → tts.done desconocido.
            MiniAppManager(
                registry = registry,
                verifier = verifier,
                installRoot = installRoot,
                downloader = { throw IllegalStateException("no download") },
                availablePlugins = { setOf("tts") },
            ).installVerifiedPackage(eventPackage())
        }
        assertTrue(error.message!!.contains("tts.done"), "got: ${error.message}")
        assertFalse(registry.isInstalled("com.example.events"))
        assertFalse(manager.installedDir("com.example.events").exists())
    }

    @Test
    fun `install accepts events the host exposes`() {
        val host = MiniAppManager(
            registry = registry,
            verifier = verifier,
            installRoot = installRoot,
            downloader = { throw IllegalStateException("no download") },
            availablePlugins = { setOf("tts") },
            availableEvents = { setOf("tts.done") },
        )
        val installed = host.installVerifiedPackage(eventPackage())
        assertEquals("com.example.events", installed.id)
        assertTrue(host.isInstalled("com.example.events"))
    }

    // ─── Robustez de reinstall (B1/B2) ──────────────────────────────────────

    private fun notesManifest(version: String, uses: List<String> = emptyList()) = """
        {
          "id": "com.example.notes",
          "name": "Notes",
          "version": "$version",
          "screens": ["home"],
          "uses": [${uses.joinToString(",") { "\"$it\"" }}]
        }
    """.trimIndent()

    private fun notesPackage(
        version: String,
        homeYaml: String = "type: list",
        uses: List<String> = emptyList(),
    ): ByteArray = zipOf(
        mapOf(
            "manifest.json" to notesManifest(version, uses),
            "screens/home.yaml" to homeYaml,
        )
    )

    @Test
    fun `failed update keeps the previously installed version intact`() {
        manager.installVerifiedPackage(notesPackage("1.0.0", "type: list"))
        assertEquals(
            "type: list",
            File(manager.installedDir("com.example.notes"), "screens/home.yaml").readText(),
        )

        // v2 inválida (usa un plugin que el host no tiene): debe fallar sin
        // tocar la v1 ya instalada.
        assertThrows(MiniAppException::class.java) {
            manager.installVerifiedPackage(notesPackage("2.0.0", "type: detail", uses = listOf("tts")))
        }

        assertTrue(manager.isInstalled("com.example.notes"), "v1 must survive a failed update")
        assertEquals(
            "type: list",
            File(manager.installedDir("com.example.notes"), "screens/home.yaml").readText(),
            "v1 content must be untouched",
        )
        assertEquals("1.0.0", registry.get("com.example.notes")?.version)
    }

    @Test
    fun `successful reinstall replaces content and notifies the change`() {
        val changed = mutableListOf<String>()
        val host = MiniAppManager(
            registry = registry,
            verifier = verifier,
            installRoot = installRoot,
            downloader = { throw IllegalStateException("no download") },
            availablePlugins = { emptySet() },
            onInstalled = { changed += it },
        )
        host.installVerifiedPackage(notesPackage("1.0.0", "type: list"))
        host.installVerifiedPackage(notesPackage("1.1.0", "type: detail"))

        assertEquals("1.1.0", registry.get("com.example.notes")?.version)
        assertEquals(
            "type: detail",
            File(host.installedDir("com.example.notes"), "screens/home.yaml").readText(),
            "reinstall must replace stale content",
        )
        assertEquals(listOf("com.example.notes", "com.example.notes"), changed)

        host.uninstall("com.example.notes")
        assertEquals(3, changed.size, "uninstall must notify too")
    }

    // ─── Permisos runtime (F5) ──────────────────────────────────────────────

    private fun permissionPackage(): ByteArray = zipOf(
        mapOf(
            "manifest.json" to """
                {"id":"com.example.perms","name":"Permisos","version":"1.0.0",
                 "screens":["detail"]}
            """.trimIndent(),
            "screens/detail.yaml" to """
                type: detail
                entity: notes
                fields: [title]
                actions:
                  - type: requestPermission
                    label: Permitir cámara
                    permission: camera
                    onSuccess:
                      - type: showSnackbar
                        message: "Cámara lista"
                    onError:
                      - type: showSnackbar
                        message: "Sin cámara no hay foto"
            """.trimIndent(),
        )
    )

    private fun permissionHost(permissions: Set<String> = setOf("android.permission.CAMERA")) =
        MiniAppManager(
            registry = registry,
            verifier = verifier,
            installRoot = installRoot,
            downloader = { throw IllegalStateException("no download") },
            availablePlugins = { emptySet() },
            availablePermissions = { permissions },
        )

    @Test
    fun `install accepts a permission the host declares`() {
        val installed = permissionHost().installVerifiedPackage(permissionPackage())
        assertEquals("com.example.perms", installed.id)
        assertTrue(permissionHost().isInstalled("com.example.perms"))
    }

    @Test
    fun `install rejects permissions the host does not declare and rolls back`() {
        val error = assertThrows(MiniAppException::class.java) {
            permissionHost(permissions = emptySet()).installVerifiedPackage(permissionPackage())
        }
        assertTrue(error.message!!.contains("android.permission.CAMERA"), "got: ${error.message}")
        assertFalse(registry.isInstalled("com.example.perms"))
        assertFalse(manager.installedDir("com.example.perms").exists())
    }

    // ─── Componentes embebidos (F4) ─────────────────────────────────────────

    private fun componentPackage(): ByteArray = zipOf(
        mapOf(
            "manifest.json" to """
                {"id":"com.example.palette","name":"Paleta","version":"1.0.0","uses":["palette"],
                 "screens":["form"]}
            """.trimIndent(),
            "screens/form.yaml" to """
                type: form
                entity: notes
                fields:
                  - title
                  - component: {plugin: palette, component: swatches, props: {field: color}}
            """.trimIndent(),
        )
    )

    private fun componentHost() = MiniAppManager(
        registry = registry,
        verifier = verifier,
        installRoot = installRoot,
        downloader = { throw IllegalStateException("no download") },
        availablePlugins = { setOf("palette") },
        availableComponents = { mapOf("palette/swatches" to listOf("field", "colors", "columns", "selected")) },
    )

    @Test
    fun `install accepts a known component`() {
        val installed = componentHost().installVerifiedPackage(componentPackage())
        assertEquals("com.example.palette", installed.id)
        assertEquals(listOf("palette"), installed.uses)
    }

    @Test
    fun `install rejects unknown components and rolls back`() {
        val error = assertThrows(MiniAppException::class.java) {
            MiniAppManager(
                registry = registry,
                verifier = verifier,
                installRoot = installRoot,
                downloader = { throw IllegalStateException("no download") },
                availablePlugins = { setOf("palette") },
            ).installVerifiedPackage(componentPackage())
        }
        assertTrue(error.message!!.contains("palette/swatches"), "got: ${error.message}")
        assertFalse(registry.isInstalled("com.example.palette"))
        assertFalse(manager.installedDir("com.example.palette").exists())
    }
}
