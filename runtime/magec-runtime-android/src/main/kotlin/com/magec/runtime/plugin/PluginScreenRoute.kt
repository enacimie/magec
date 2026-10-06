package com.magec.runtime.plugin

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import com.magec.runtime.ui.ErrorScreen
import org.koin.java.KoinJavaComponent

/**
 * Renderiza una pantalla aportada por un plugin de fábrica.
 *
 * El codegen la emite para pantallas `type: plugin` de app.yaml:
 *
 * ```yaml
 * screens:
 *   Sensores:
 *     type: plugin
 *     plugin: sensors
 *     screen: live
 * ```
 *
 * Si el plugin no está activo o la pantalla no existe, se muestra un error
 * honesto en lugar de una pantalla vacía.
 */
@Composable
fun PluginScreenRoute(
    pluginId: String,
    screenId: String,
    navController: NavController,
    params: Map<String, String> = emptyMap(),
) {
    // Koin puede no estar listo (preview, test, arranque): un error honesto
    // en vez de lanzar desde composición.
    val registry = androidx.compose.runtime.remember {
        runCatching { KoinJavaComponent.getKoin().get<PluginRegistry>() }.getOrNull()
    }
    if (registry == null) {
        ErrorScreen(message = "PluginRegistry is not available yet (Koin not started).")
        return
    }
    val screen = registry.activeScreen(pluginId, screenId)
    when {
        screen == null -> ErrorScreen(
            message = "Plugin screen '$pluginId/$screenId' is not available. " +
                "Check that the plugin is declared in app.yaml's plugins list."
        )
        params.isNotEmpty() && screen.composableWithParams == null -> ErrorScreen(
            message = "Plugin screen '$pluginId/$screenId' does not accept params, " +
                "but app.yaml declares ${params.keys.joinToString(", ")}."
        )
        params.isNotEmpty() -> screen.composableWithParams!!.invoke(navController, params)
        else -> screen.composable(navController)
    }
}
