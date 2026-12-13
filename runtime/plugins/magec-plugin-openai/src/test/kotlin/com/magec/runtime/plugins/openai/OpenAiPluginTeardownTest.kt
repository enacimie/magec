package com.magec.runtime.plugins.openai

import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test

/**
 * Client life cycle (hook M11/B14): same as `http` - the
 * teardown does not create a client just to close it, it closes the existing one and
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
