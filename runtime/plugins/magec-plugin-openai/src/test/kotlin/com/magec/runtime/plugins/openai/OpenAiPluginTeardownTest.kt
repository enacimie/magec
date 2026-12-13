package com.magec.runtime.plugins.openai

import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test

/**
 * Ciclo de vida del cliente (hook M11/B14): igual que `http` — el
 * teardown no crea un cliente para cerrarlo, cierra el que existe y
 * re-arms the lazy. No networking: construction/closing only.
 */
class OpenAiPluginTeardownTest {

    @Test
    fun `teardown on a fresh plugin creates nothing and does not throw`() {
        OpenAiPlugin().onTeardown()
    }

    @Test
    fun `teardown closes the client and the next use recreates it`() {
        val plugin = OpenAiPlugin()
        val first = plugin.client
        plugin.onTeardown()
        val second = plugin.client
        assertNotSame(first, second, "client must be recreated after teardown")
        plugin.onTeardown()
    }
}
