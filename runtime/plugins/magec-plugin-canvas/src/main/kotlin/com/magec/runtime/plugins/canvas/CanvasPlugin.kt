package com.magec.runtime.plugins.canvas

import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen

/**
 * Plugin de fábrica: lienzo de dibujo libre con export PNG/base64.
 *
 * Acciones:
 * - `canvas.clear` → `{cleared: true}`
 * - `canvas.undo` → `{undone: bool}`
 * - `canvas.setColor` (`color`: "#RRGGBB") → `{color}`
 * - `canvas.toBase64` → `{base64, width, height}` del dibujo actual
 *   (requiere que la pantalla de dibujo esté abierta al menos una vez para
 *   conocer las dimensiones del lienzo; si no, devuelve error legible)
 *
 * Pantalla: `type: plugin`, `plugin: canvas`, `screen: draw`.
 */
class CanvasPlugin : MagecPlugin {
    override val id = "canvas"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null
    private val state = DrawingState()

    override fun configure(config: Map<String, String>) {
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        registry.registerAction("canvas.clear") {
            // Mismo contrato honesto que toBase64: sin pantalla abierta no hay
            // lienzo que limpiar (el estado es global del plugin y limpiarlo a
            // ciegas sorprendería; P5).
            if (state.viewport.value == null) {
                ActionResult.Error(
                    "El lienzo no está abierto: la pantalla 'draw' del plugin canvas debe estar abierta para limpiarlo",
                )
            } else {
                state.clear()
                ActionResult.Success(mapOf("cleared" to true))
            }
        }

        registry.registerAction("canvas.undo") {
            if (state.viewport.value == null) {
                ActionResult.Error(
                    "El lienzo no está abierto: la pantalla 'draw' del plugin canvas debe estar abierta para deshacer",
                )
            } else {
                ActionResult.Success(mapOf("undone" to state.undo()))
            }
        }

        registry.registerAction("canvas.setColor") { input ->
            val argb = CanvasColors.parseArgb(input.params["color"] as? String)
            if (argb == null) {
                ActionResult.Error("canvas.setColor requires a 'color' parameter like \"#RRGGBB\"")
            } else if (state.viewport.value == null) {
                ActionResult.Error(
                    "El lienzo no está abierto: la pantalla 'draw' del plugin canvas debe estar abierta para fijar el color",
                )
            } else {
                state.setColor(argb)
                ActionResult.Success(mapOf("color" to CanvasColors.formatArgb(argb)))
            }
        }

        registry.registerAction("canvas.toBase64") {
            val viewport = state.viewport.value
            if (viewport == null) {
                ActionResult.Error(
                    "El lienzo todavía no tiene dimensiones: abre la pantalla 'draw' del plugin canvas al menos una vez",
                )
            } else if (state.isEmpty()) {
                // Exportar un lienzo vacío es técnicamente válido, pero casi
                // siempre indica que la cadena se lanzó antes de dibujar.
                ActionResult.Error("El lienzo está vacío: nada que exportar")
            } else {
                val base64 = DrawingRenderer.toBase64(state, viewport.first, viewport.second)
                ActionResult.Success(
                    mapOf(
                        "base64" to base64,
                        "width" to viewport.first,
                        "height" to viewport.second,
                    )
                )
            }
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "canvas/draw",
            label = "Dibujo",
        ) { navController: NavController -> CanvasDrawScreen(navController, state) },
    )

    override fun config(): PluginConfig? = config
}
