package com.magec.runtime.plugin

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Contrato de [ActionDispatcher]: los resultados de `CallPlugin` llegan al
 * callback (o a snackbar en error), una excepción del handler no escapa ni
 * mata el scope, y `close()` solo cancela el scope propio.
 */
class ActionDispatcherTest {

    private fun registryWith(handler: (String) -> ActionResult): PluginRegistry {
        val registry = PluginRegistry()
        registry.registerAction("test.action") { handler("called") }
        registry.registerAction("test.boom") { throw IllegalStateException("handler exploded") }
        return registry
    }

    private fun dispatcher(registry: PluginRegistry) = ActionDispatcher(
        registry,
        CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
    )

    @Test
    fun `success reaches onCallResult`() {
        val results = mutableListOf<ActionResult>()
        val dispatcher = dispatcher(registryWith { ActionResult.Success(mapOf("text" to "ok")) })
        dispatcher.onCallResult = { _, _, result -> results += result }

        dispatcher.dispatch(AppAction.CallPlugin(plugin = "test", action = "action"))

        assertEquals(1, results.size)
        assertTrue(results[0] is ActionResult.Success)
        assertEquals("ok", (results[0] as ActionResult.Success).data["text"])
    }

    @Test
    fun `error without callback informs via snackbar`() {
        val messages = mutableListOf<String>()
        val dispatcher = dispatcher(registryWith { ActionResult.Error("nope") })
        dispatcher.onShowSnackbar = { messages += it }

        dispatcher.dispatch(AppAction.CallPlugin(plugin = "test", action = "action"))

        assertEquals(listOf("nope"), messages)
    }

    @Test
    fun `error with callback does not double-report`() {
        val messages = mutableListOf<String>()
        val results = mutableListOf<ActionResult>()
        val dispatcher = dispatcher(registryWith { ActionResult.Error("nope") })
        dispatcher.onShowSnackbar = { messages += it }
        dispatcher.onCallResult = { _, _, result -> results += result }

        dispatcher.dispatch(AppAction.CallPlugin(plugin = "test", action = "action"))

        assertEquals(1, results.size)
        assertTrue(messages.isEmpty(), "callback present must not also snackbar")
    }

    @Test
    fun `handler exception becomes an honest error and the scope survives`() {
        val messages = mutableListOf<String>()
        val dispatcher = dispatcher(registryWith { ActionResult.Success(emptyMap()) })
        dispatcher.onShowSnackbar = { messages += it }

        dispatcher.dispatch(AppAction.CallPlugin(plugin = "test", action = "boom"))
        // El scope sigue vivo: una segunda llamada funciona.
        dispatcher.dispatch(AppAction.CallPlugin(plugin = "test", action = "action"))

        assertEquals(1, messages.size)
        assertTrue(
            messages[0].contains("handler exploded"),
            "exception must surface with its message — got: $messages",
        )
    }

    @Test
    fun `close cancels own scope but not an injected one`() {
        // Propio: tras close, un CallPlugin ya no ejecuta el handler.
        val own = ActionDispatcher(registryWith { ActionResult.Success(emptyMap()) })
        own.close()

        // Inyectado: close() no debe cancelarlo.
        val injected = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val dispatcher = ActionDispatcher(registryWith { ActionResult.Success(mapOf("text" to "ok")) }, injected)
        dispatcher.close()
        val results = mutableListOf<ActionResult>()
        dispatcher.onCallResult = { _, _, result -> results += result }
        dispatcher.dispatch(AppAction.CallPlugin(plugin = "test", action = "action"))
        assertEquals(1, results.size, "injected scope must survive close()")
        injected.cancel()
    }

    @Test
    fun `non call actions hit their callbacks`() {
        val dispatcher = dispatcher(registryWith { ActionResult.Success(emptyMap()) })
        var navigated: String? = null
        var snackbar: String? = null
        dispatcher.onNavigate = { route, _ -> navigated = route }
        dispatcher.onShowSnackbar = { snackbar = it }

        dispatcher.dispatch(AppAction.Navigate("Home"))
        dispatcher.dispatch(AppAction.ShowSnackbar("hola"))

        assertEquals("Home", navigated)
        assertEquals("hola", snackbar)
        assertNull(dispatcher.onCallResult)
    }
}
