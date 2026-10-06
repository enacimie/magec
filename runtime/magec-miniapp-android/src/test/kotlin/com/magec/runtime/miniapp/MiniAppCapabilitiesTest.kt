package com.magec.runtime.miniapp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MiniAppCapabilitiesTest {

    private fun pluginScreen(plugin: String) = MiniAppScreen(
        type = MiniAppScreenType.PLUGIN,
        plugin = plugin,
        screen = "chat",
    )

    @Test
    fun `referenced plugins come from plugin screens only`() {
        val screens = mapOf(
            "home" to MiniAppScreen(type = MiniAppScreenType.LIST),
            "chat" to pluginScreen("openai"),
            "draw" to pluginScreen("canvas"),
        )
        assertEquals(setOf("openai", "canvas"), MiniAppCapabilities.referencedPlugins(screens))
        assertEquals(emptySet<String>(), MiniAppCapabilities.referencedPlugins(emptyMap()))
    }

    @Test
    fun `verify accepts declared capabilities present in the host`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("openai", "canvas"),
            referenced = setOf("openai"),
            available = setOf("openai", "canvas", "speech"),
        )
        assertTrue(verdict.isSuccess)
        assertEquals(setOf("openai", "canvas"), verdict.getOrThrow())
    }

    @Test
    fun `verify rejects capabilities the host does not include`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("openai", "sensors"),
            referenced = emptySet(),
            available = setOf("openai"),
        )
        assertTrue(verdict.isFailure)
        val message = verdict.exceptionOrNull()!!.message!!
        assertTrue(message.contains("sensors"), "got: $message")
        assertTrue(message.contains("plugins:"), "the message must tell how to fix it: $message")
    }

    @Test
    fun `verify rejects screens using plugins that uses does not declare`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("openai"),
            referenced = setOf("canvas"),
            available = setOf("openai", "canvas"),
        )
        assertTrue(verdict.isFailure)
        val message = verdict.exceptionOrNull()!!.message!!
        assertTrue(message.contains("canvas"), "got: $message")
        assertTrue(message.contains("uses"), "got: $message")
    }

    @Test
    fun `verify reports every problem at once`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("missing-host"),
            referenced = setOf("undeclared"),
            available = emptySet(),
        )
        val message = verdict.exceptionOrNull()!!.message!!
        assertTrue(message.contains("undeclared"), "got: $message")
        assertTrue(message.contains("missing-host"), "got: $message")
    }
}
