package com.magec.runtime.plugin

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Contract of `PluginRegistry.teardown()` (hook M11/B14): every
 * plugin receives `onTeardown`, a failing one does not stop the rest and its
 * reason is returned with its id. It never throws.
 */
class PluginRegistryTeardownTest {

    private class FakePlugin(
        override val id: String,
        private val teardownAction: () -> Unit = {},
    ) : MagecPlugin {
        var tornDown = 0
        override val version = "1.0.0"
        override fun register(registry: PluginRegistry) {}
        override fun screens(): List<PluginScreen> = emptyList()
        override fun config(): PluginConfig? = null
        override fun onTeardown() {
            tornDown++
            teardownAction()
        }
    }

    @Test
    fun `teardown reaches every plugin and reports nothing when all is well`() {
        val registry = PluginRegistry()
        val a = FakePlugin("a")
        val b = FakePlugin("b")
        registry.registerPlugin(a)
        registry.registerPlugin(b)

        assertEquals(emptyList<String>(), registry.teardown())
        assertEquals(1, a.tornDown)
        assertEquals(1, b.tornDown)
    }

    @Test
    fun `a failing plugin does not block the rest and is reported with its id`() {
        val registry = PluginRegistry()
        val bad = FakePlugin("bad") { throw IllegalStateException("boom nativo") }
        val good = FakePlugin("good")
        registry.registerPlugin(bad)
        registry.registerPlugin(good)

        val failures = registry.teardown()

        assertEquals(1, failures.size)
        assertTrue(failures[0].startsWith("bad: "), "failure must carry the plugin id — got: $failures")
        assertTrue(failures[0].contains("boom nativo"), "failure must carry the cause — got: $failures")
        assertEquals(1, good.tornDown, "the healthy plugin must still be torn down")
    }

    @Test
    fun `teardown on an empty registry is a no-op`() {
        assertEquals(emptyList<String>(), PluginRegistry().teardown())
    }

    @Test
    fun `teardown is idempotent`() {
        val registry = PluginRegistry()
        val plugin = FakePlugin("a")
        registry.registerPlugin(plugin)

        registry.teardown()
        assertEquals(emptyList<String>(), registry.teardown())
        assertEquals(2, plugin.tornDown)
    }
}
