package com.magec.runtime.plugins.http

import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test

/**
 * Ciclo de vida del cliente (hook M11/B14): el teardown no crea un
 * cliente para cerrarlo, cierra el que existe y rearma el lazy para
 * the plugin stays usable. No networking: construction/closing only.
 */
class HttpPluginTeardownTest {

    @Test
    fun `teardown on a fresh plugin creates nothing and does not throw`() {
        HttpPlugin().onTeardown()
    }

    @Test
    fun `teardown closes the client and the next use recreates it`() {
        val plugin = HttpPlugin()
        val first = plugin.client
        plugin.onTeardown()
        val second = plugin.client
        assertNotSame(first, second, "client must be recreated after teardown")
        plugin.onTeardown()
    }
}
