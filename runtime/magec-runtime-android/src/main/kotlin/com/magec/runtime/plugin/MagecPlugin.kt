package com.magec.runtime.plugin

import androidx.compose.runtime.Composable
import androidx.navigation.NavController

/**
 * Base interface for factory plugins.
 *
 * A factory plugin is a module compiled into the APK that provides:
 * - Pre-designed UI (screens and components)
 * - Business logic (services, repositories)
 * - Integration with external services
 * - Declarative configuration in app.yaml
 *
 * The developer only declares `plugins: [payments]` in app.yaml
 * and gets all the functionality without writing code.
 */
interface MagecPlugin {
    /** Unique identifier of the plugin (e.g. "payments", "analytics") */
    val id: String

    /** Plugin version (semver) */
    val version: String

    /**
     * Registers the plugin in the PluginRegistry.
     * Called when the app starts.
     */
    fun register(registry: PluginRegistry)

    /**
     * Screens provided by the plugin.
     * They are registered in the NavGraph automatically.
     */
    fun screens(): List<PluginScreen>

    /**
     * Plugin configuration.
     * May be null when no configuration is required.
     */
    fun config(): PluginConfig?

    /**
     * Applies the declarative configuration from app.yaml.
     *
     * The generator emits `plugin.configure(mapOf("clave" to "valor", ...))`
     * with the keys exactly as written in app.yaml; each plugin
     * interprets the ones it knows and applies defaults to the rest.
     * The default implementation ignores the configuration.
     */
    fun configure(config: Map<String, String>) {}

    /**
     * Whether the plugin is active by default.
     * It can be changed at runtime.
     */
    val enabledByDefault: Boolean get() = true

    /**
     * Libera recursos nativos (hilos, conexiones, motores).
     *
     * The registry invokes it via [PluginRegistry.teardown]; the
     * default implementation does nothing. It must be idempotent and
     * must not throw: the registry isolates per-plugin failures anyway.
     * After teardown the plugin remains usable (its lazies are re-created).
     */
    fun onTeardown() {}
}

/**
 * Screen provided by a plugin.
 *
 * `route` is the full canonical route (e.g. "sensors/live"); apps reference it
 * by screen name with `type: plugin` + `screen: live`.
 * [composableWithParams] lets it receive the `params:` declared in app.yaml;
 * when an app passes params to a screen that does not support them, the navigation
 * shows an honest error (they are not silently ignored).
 *
 * The parameter order keeps `composable` last so the usage with
 * trailing lambda siga siendo natural: `PluginScreen("ruta", "Label") { nav -> }`.
 */
data class PluginScreen(
    val route: String,
    val label: String,
    val composableWithParams: (@Composable (navController: NavController, params: Map<String, String>) -> Unit)? = null,
    val composable: @Composable (navController: NavController) -> Unit,
)

/**
 * Configuration of a plugin.
 */
interface PluginConfig {
    val values: Map<String, String>
}

/**
 * Base implementation of PluginConfig.
 */
data class PluginConfigImpl(
    override val values: Map<String, String>
) : PluginConfig
