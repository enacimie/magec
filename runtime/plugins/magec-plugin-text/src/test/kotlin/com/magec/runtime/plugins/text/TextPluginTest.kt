package com.magec.runtime.plugins.text

import com.magec.runtime.plugin.ActionInput
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.PluginRegistry
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Wiring del plugin `text`: cada acción registrada devuelve `{value}` con el
 * tipo correcto, y los params inválidos dan un error legible (nunca un
 * resultado silenciosamente incorrecto).
 */
class TextPluginTest {

    private fun registry(): PluginRegistry {
        val registry = PluginRegistry()
        registry.registerPlugin(TextPlugin())
        return registry
    }

    private fun dispatch(action: String, params: Map<String, Any?>) = runBlocking {
        registry().dispatchAction("text.$action", ActionInput(params))
    }

    private fun value(result: ActionResult): Any? =
        (result as ActionResult.Success).data["value"]

    @Test
    fun `after extracts the id from a piped watch url`() {
        val result = dispatch("after", mapOf("text" to "/watch?v=abcdef", "delimiter" to "="))
        assertEquals("abcdef", value(result))
    }

    @Test
    fun `length returns an Int and contains a Boolean`() {
        assertEquals(5, value(dispatch("length", mapOf("text" to "hello"))))
        assertEquals(true, value(dispatch("contains", mapOf("text" to "hello", "search" to "ell"))))
    }

    @Test
    fun `extract uses the capture group`() {
        val result = dispatch(
            "extract",
            mapOf("text" to "id=abc&x=1", "pattern" to "id=([^&]+)"),
        )
        assertEquals("abc", value(result))
    }

    @Test
    fun `missing required parameter is a readable error`() {
        val result = dispatch("after", mapOf("text" to "x"))
        assertTrue(result is ActionResult.Error)
        assertTrue((result as ActionResult.Error).message.contains("delimiter"), "got: ${result.message}")
    }

    @Test
    fun `non-integer index is a readable error`() {
        val result = dispatch("substring", mapOf("text" to "hello", "start" to "abc"))
        assertTrue(result is ActionResult.Error)
        assertTrue((result as ActionResult.Error).message.contains("start"), "got: ${result.message}")
    }
}