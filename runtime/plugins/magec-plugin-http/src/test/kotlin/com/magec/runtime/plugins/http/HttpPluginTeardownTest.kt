package com.magec.runtime.plugins.http

import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test

/**
 * Client life cycle (hook M11/B14): teardown does not create a
 * client just to close it, it closes the existing one and re-arms the lazy so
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
