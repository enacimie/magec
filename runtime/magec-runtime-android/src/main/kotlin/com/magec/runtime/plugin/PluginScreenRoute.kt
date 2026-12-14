package com.magec.runtime.plugin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.magec.runtime.ui.ErrorScreen
import org.koin.java.KoinJavaComponent

/**
 * Renders a screen provided by a factory plugin.
 *
 * The codegen emits it for app.yaml's `type: plugin` screens:
 *
 * ```yaml
 * screens:
 *   Sensores:
 *     type: plugin
 *     plugin: sensors
 *     screen: live
 * ```
 *
 * When the plugin is not active or the screen does not exist, an honest error
 * is shown instead of a blank screen.
 *
 * The content is mounted on a [Surface] with the theme's own color: capability
 * screens compose their layout without a Scaffold, so without a painted background
 * the activity window showed through it (the window background is a static
 * resource, which made dark themes render dark text on white: 1.70:1 measured).
 */
@Composable
fun PluginScreenRoute(
    pluginId: String,
    screenId: String,
    navController: NavController,
    params: Map<String, String> = emptyMap(),
) {
    // Koin may not be ready (preview, test, startup): an honest error
    // instead of throwing from composition.
    val registry = androidx.compose.runtime.remember {
        runCatching { KoinJavaComponent.getKoin().get<PluginRegistry>() }.getOrNull()
    }
    if (registry == null) {
        ErrorScreen(message = "PluginRegistry is not available yet (Koin not started).")
        return
    }
    val screen = registry.activeScreen(pluginId, screenId)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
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
}
