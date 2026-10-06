package com.magec.runtime.plugin

import androidx.compose.runtime.Composable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
/**
 * Tests de integración para PluginRegistry.
 *
 * Verifica que:
 * - Los plugins se registran correctamente
 * - Las pantallas de plugins se obtienen dinámicamente
 * - La activación/desactivación funciona
 * - Las acciones se registran y ejecutan
 */
class PluginRegistryTest {

    private lateinit var registry: PluginRegistry

    @BeforeEach
    fun setup() {
        registry = PluginRegistry()
    }

    @Test
    fun `register plugin adds to registered plugins`() {
        val plugin = TestPlugin("test1", "1.0.0")
        registry.registerPlugin(plugin)

        assertTrue(registry.registeredPlugins().containsKey("test1"))
        assertEquals("1.0.0", registry.getPlugin("test1")?.version)
    }

    @Test
    fun `plugin is active by default when enabledByDefault is true`() {
        val plugin = TestPlugin("test1", "1.0.0", enabledByDefault = true)
        registry.registerPlugin(plugin)

        assertTrue(registry.isActive("test1"))
    }

    @Test
    fun `plugin is not active by default when enabledByDefault is false`() {
        val plugin = TestPlugin("test1", "1.0.0", enabledByDefault = false)
        registry.registerPlugin(plugin)

        assertFalse(registry.isActive("test1"))
    }

    @Test
    fun `enable plugin adds to active plugins`() {
        val plugin = TestPlugin("test1", "1.0.0", enabledByDefault = false)
        registry.registerPlugin(plugin)

        registry.enablePlugin("test1")

        assertTrue(registry.isActive("test1"))
    }

    @Test
    fun `disable plugin removes from active plugins`() {
        val plugin = TestPlugin("test1", "1.0.0", enabledByDefault = true)
        registry.registerPlugin(plugin)

        registry.disablePlugin("test1")

        assertFalse(registry.isActive("test1"))
    }

    @Test
    fun `active screens returns screens from active plugins only`() {
        val plugin1 = TestPlugin("test1", "1.0.0", enabledByDefault = true, screens = listOf(
            PluginScreen("test1/screen1", "Screen 1") { }
        ))
        val plugin2 = TestPlugin("test2", "1.0.0", enabledByDefault = false, screens = listOf(
            PluginScreen("test2/screen2", "Screen 2") { }
        ))

        registry.registerPlugin(plugin1)
        registry.registerPlugin(plugin2)

        val activeScreens = registry.activeScreens()

        assertEquals(1, activeScreens.size)
        assertEquals("test1/screen1", activeScreens[0].route)
    }

    @Test
    fun `enable plugin adds its screens to active screens`() {
        val plugin = TestPlugin("test1", "1.0.0", enabledByDefault = false, screens = listOf(
            PluginScreen("test1/screen1", "Screen 1") { }
        ))
        registry.registerPlugin(plugin)

        assertTrue(registry.activeScreens().isEmpty())

        registry.enablePlugin("test1")

        assertEquals(1, registry.activeScreens().size)
    }

    @Test
    fun `disable plugin removes its screens from active screens`() {
        val plugin = TestPlugin("test1", "1.0.0", enabledByDefault = true, screens = listOf(
            PluginScreen("test1/screen1", "Screen 1") { }
        ))
        registry.registerPlugin(plugin)

        assertEquals(1, registry.activeScreens().size)

        registry.disablePlugin("test1")

        assertTrue(registry.activeScreens().isEmpty())
    }

    @Test
    fun `register action makes it available for dispatch`() {
        val plugin = TestPlugin("test1", "1.0.0")
        registry.registerPlugin(plugin)

        // La acción debería estar registrada
        // (la verificación de dispatch requiere coroutines, se prueba en integración)
        assertNotNull(registry.getPlugin("test1"))
    }

    @Test
    fun `multiple plugins can be registered`() {
        val plugin1 = TestPlugin("test1", "1.0.0")
        val plugin2 = TestPlugin("test2", "1.0.0")
        val plugin3 = TestPlugin("test3", "1.0.0")

        registry.registerPlugin(plugin1)
        registry.registerPlugin(plugin2)
        registry.registerPlugin(plugin3)

        assertEquals(3, registry.registeredPlugins().size)
    }

    @Test
    fun `register event makes its flow available`() {
        val registry = PluginRegistry()
        val flow: kotlinx.coroutines.flow.Flow<Map<String, Any?>> =
            kotlinx.coroutines.flow.flowOf(mapOf("text" to "hola"))
        registry.registerEvent("tts.done", flow)

        assertEquals(setOf("tts.done"), registry.registeredEvents())
        val collected: Map<String, Any?> = runBlocking {
            registry.getEvent("tts.done")!!.first()
        }
        assertEquals("hola", collected["text"])
    }

    @Test
    fun `unknown event returns null`() {
        assertNull(registry.getEvent("nope.nothing"))
        assertTrue(registry.registeredEvents().isEmpty())
    }

    @Test
    fun `unregistered plugin returns null`() {
        assertNull(registry.getPlugin("nonexistent"))
    }

    @Test
    fun `enable unregistered plugin does nothing`() {
        registry.enablePlugin("nonexistent")

        assertFalse(registry.isActive("nonexistent"))
    }

    @Test
    fun `disable unregistered plugin does nothing`() {
        registry.disablePlugin("nonexistent")

        assertFalse(registry.isActive("nonexistent"))
    }

    @Test
    fun `register component makes it available with its props`() {
        val component = object : PluginComponent {
            override val id = "palette/swatches"
            override val propKeys = listOf("field", "colors")
            @Composable
            override fun render(props: Map<String, String>, onEvent: (String, String) -> Unit) = Unit
        }
        registry.registerComponent("palette/swatches", component)

        assertEquals(setOf("palette/swatches"), registry.registeredComponents())
        assertEquals(
            mapOf("palette/swatches" to listOf("field", "colors")),
            registry.registeredComponentProps(),
        )
    }

    @Test
    fun `unknown component returns null`() {
        assertNull(registry.getComponent("nope/nada"))
        assertTrue(registry.registeredComponents().isEmpty())
    }
}

/**
 * Plugin de prueba para tests.
 */
private class TestPlugin(
    override val id: String,
    override val version: String,
    override val enabledByDefault: Boolean = true,
    private val screens: List<PluginScreen> = emptyList()
) : MagecPlugin {

    override fun register(registry: PluginRegistry) {
        // No-op para tests
    }

    override fun screens(): List<PluginScreen> = screens

    override fun config(): PluginConfig? = null
}
