package com.magec.runtime.miniapp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * Tests del registro de mini-apps.
 *
 * Cubre registro, activación/desactivación, rutas y persistencia real
 * (fichero JSON), tanto en memoria como en disco.
 */
class MiniAppRegistryTest {

    private lateinit var storage: InMemoryMiniAppStorage
    private lateinit var registry: MiniAppRegistry

    @BeforeEach
    fun setup() {
        storage = InMemoryMiniAppStorage()
        registry = MiniAppRegistry(storage)
    }

    private fun miniApp(
        id: String = "com.example.notes",
        enabled: Boolean = true,
        screens: List<String> = listOf("home", "detail"),
    ) = MiniApp(
        id = id,
        name = "Notes",
        version = "1.0.0",
        isEnabled = enabled,
        screens = screens,
    )

    @Test
    fun `register adds miniapp`() {
        registry.register(miniApp())

        assertTrue(registry.isInstalled("com.example.notes"))
        assertEquals("1.0.0", registry.get("com.example.notes")?.version)
    }

    @Test
    fun `register replaces same id`() {
        registry.register(miniApp())
        registry.register(miniApp().copy(version = "1.1.0"))

        assertEquals(1, registry.getAll().size)
        assertEquals("1.1.0", registry.get("com.example.notes")?.version)
    }

    @Test
    fun `unregister removes miniapp`() {
        registry.register(miniApp())
        registry.unregister("com.example.notes")

        assertFalse(registry.isInstalled("com.example.notes"))
        assertNull(registry.get("com.example.notes"))
    }

    @Test
    fun `toggle flips enabled state`() {
        registry.register(miniApp(enabled = true))

        assertTrue(registry.isActive("com.example.notes"))
        registry.toggle("com.example.notes")
        assertFalse(registry.isActive("com.example.notes"))
        registry.toggle("com.example.notes")
        assertTrue(registry.isActive("com.example.notes"))
    }

    @Test
    fun `getActive filters disabled`() {
        registry.register(miniApp(id = "a", enabled = true))
        registry.register(miniApp(id = "b", enabled = false))

        val active = registry.getActive()
        assertEquals(1, active.size)
        assertEquals("a", active[0].id)
    }

    @Test
    fun `getRoutes returns routes only for active miniapps`() {
        registry.register(miniApp(id = "a", enabled = true, screens = listOf("home", "detail")))
        registry.register(miniApp(id = "b", enabled = false, screens = listOf("home")))

        val routes = registry.getRoutes()

        assertEquals(2, routes.size)
        assertTrue(routes.any { it.route == "a/home" })
        assertTrue(routes.any { it.route == "a/detail" })
        assertFalse(routes.any { it.miniAppId == "b" })
    }

    @Test
    fun `getRoutes label capitalizes screen id`() {
        registry.register(miniApp(screens = listOf("home")))

        assertEquals("Home", registry.getRoutes().first().label)
    }

    @Test
    fun `changes propagate to storage`() {
        registry.register(miniApp())
        assertEquals(1, storage.load().size)

        registry.toggle("com.example.notes")
        assertFalse(storage.load().first().isEnabled)

        registry.unregister("com.example.notes")
        assertTrue(storage.load().isEmpty())
    }

    @Test
    fun `registry loads persisted miniapps on creation`() {
        storage.save(listOf(miniApp(id = "persisted")))

        val restored = MiniAppRegistry(storage)

        assertTrue(restored.isInstalled("persisted"))
    }

    @Test
    fun `file storage round-trips miniapps`(@TempDir tempDir: Path) {
        val file = File(tempDir.toFile(), "miniapps/registry.json")
        val fileStorage = FileMiniAppStorage(file)

        val fileRegistry = MiniAppRegistry(fileStorage)
        fileRegistry.register(miniApp(screens = listOf("home", "form")))
        fileRegistry.toggle("com.example.notes") // disable before saving state check

        // New instance reads from disk
        val reloaded = MiniAppRegistry(FileMiniAppStorage(file))
        assertEquals(1, reloaded.getAll().size)
        assertEquals("com.example.notes", reloaded.getAll()[0].id)
        assertEquals(listOf("home", "form"), reloaded.getAll()[0].screens)
        assertFalse(reloaded.getAll()[0].isEnabled)
    }

    @Test
    fun `corrupt registry file loads as empty without crashing`(@TempDir tempDir: Path) {
        val file = File(tempDir.toFile(), "registry.json")
        file.writeText("{not valid json]")

        val fileStorage = FileMiniAppStorage(file)
        val restored = MiniAppRegistry(fileStorage)

        assertTrue(restored.getAll().isEmpty())
        // La corrupción deja una copia para diagnóstico (no pérdida silenciosa).
        val backups = file.parentFile.listFiles { f -> f.name.startsWith("registry.json.corrupt.") }
        assertEquals(1, backups?.size, "corrupt file must be preserved for diagnosis")
        // And it recovers on next write
        restored.register(miniApp())
        assertEquals(1, MiniAppRegistry(FileMiniAppStorage(file)).getAll().size)
    }
}
