package com.magec.runtime.plugin

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Central registry of factory plugins.
 *
 * Gestiona:
 * - Plugins compiled into the APK (enable/disable-able)
 * - Acciones, componentes, funciones, validadores, auth providers, data sources
 * - Activation state of each plugin
 */
class PluginRegistry {
    // Concurrent: `register*` runs at startup and `dispatchAction`/
    // `getEvent` se leen desde cualquier hilo (collectors de eventos,
    // screen coroutines). A plain HashMap gets corrupted with concurrent writes
    // concurrentes.
    private val plugins = java.util.concurrent.ConcurrentHashMap<String, MagecPlugin>()
    private val actions = java.util.concurrent.ConcurrentHashMap<String, ActionHandler>()
    private val components = java.util.concurrent.ConcurrentHashMap<String, PluginComponent>()
    private val functions = java.util.concurrent.ConcurrentHashMap<String, PluginFunction>()
    private val validators = java.util.concurrent.ConcurrentHashMap<String, PluginValidator>()
    private val authProviders = java.util.concurrent.ConcurrentHashMap<String, AuthProvider>()
    private val dataSources = java.util.concurrent.ConcurrentHashMap<String, DataSource>()

    private val _activePlugins = MutableStateFlow<Set<String>>(emptySet())
    val activePlugins: StateFlow<Set<String>> = _activePlugins.asStateFlow()

    /**
     * Registers a factory plugin.
     * Called when the app starts.
     */
    fun registerPlugin(plugin: MagecPlugin) {
        plugins[plugin.id] = plugin
        plugin.register(this)
        if (plugin.enabledByDefault) {
            _activePlugins.update { it + plugin.id }
        }
    }

    /**
     * Activates a plugin at runtime.
     */
    fun enablePlugin(pluginId: String) {
        if (plugins.containsKey(pluginId)) {
            _activePlugins.update { it + pluginId }
        }
    }

    /**
     * Deactivates a plugin at runtime.
     */
    fun disablePlugin(pluginId: String) {
        _activePlugins.update { it - pluginId }
    }

    /**
     * Checks whether a plugin is active.
     */
    fun isActive(pluginId: String): Boolean = _activePlugins.value.contains(pluginId)

    /**
     * Gets a registered plugin.
     */
    fun getPlugin(pluginId: String): MagecPlugin? = plugins[pluginId]

    /**
     * All registered plugins.
     */
    fun registeredPlugins(): Map<String, MagecPlugin> = plugins.toMap()

    /**
     * Releases the resources of all registered plugins.
     *
     * Each plugin runs isolated: a failing one does not stop the rest and its
     * reason is returned in the list (empty when all went well). It never
     * throws. Idempotent: plugins re-create their lazies when reused.
     */
    fun teardown(): List<String> {
        val failures = mutableListOf<String>()
        for (plugin in plugins.values) {
            runCatching { plugin.onTeardown() }.onFailure { error ->
                failures += "${plugin.id}: ${error.message ?: error.javaClass.simpleName}"
            }
        }
        return failures
    }

    /**
     * Ids of the plugins compiled into this app (registered).
     *
     * This is the list mini-apps are verified against: a mini-app
     * declaring capabilities the host lacks is not installed.
     */
    fun registeredIds(): Set<String> = plugins.keys.toSet()

    /**
     * Screens of all active plugins.
     */
    fun activeScreens(): List<PluginScreen> {
        return _activePlugins.value.mapNotNull { plugins[it] }
            .flatMap { it.screens() }
    }

    /**
     * Specific screen of an active plugin, by screen id (the last
     * route segment or the full route). Null when the plugin is not
     * active or the screen does not exist - the caller decides how to report it.
     */
    fun activeScreen(pluginId: String, screenId: String): PluginScreen? {
        if (!_activePlugins.value.contains(pluginId)) return null
        return plugins[pluginId]?.screens()?.firstOrNull {
            it.route == screenId || it.route.substringAfterLast('/') == screenId
        }
    }

    // ─── Registro de extensiones ─────────────────────────────────────────────

    fun registerAction(id: String, handler: ActionHandler) { actions[id] = handler }
    fun registerComponent(id: String, component: PluginComponent) { components[id] = component }
    fun registerFunction(id: String, fn: PluginFunction) { functions[id] = fn }
    fun registerValidator(id: String, validator: PluginValidator) { validators[id] = validator }
    fun registerAuthProvider(id: String, provider: AuthProvider) { authProviders[id] = provider }
    fun registerDataSource(id: String, source: DataSource) { dataSources[id] = source }

    // ─── Eventos en streaming (F3) ─────────────────────────────────────────

    private val events = mutableMapOf<String, Flow<Map<String, Any?>>>()

    /**
     * Registers an event flow (`"tts.done"`, `"sensors.motion"`...).
     * The map is flat (same keys as the actions) so `${event.x}`
     * works just like `${result.x}`.
     */
    fun registerEvent(id: String, flow: Flow<Map<String, Any?>>) { events[id] = flow }

    /** Flow of an event, or null when no plugin registered it. */
    fun getEvent(id: String): Flow<Map<String, Any?>>? = events[id]

    /** Ids of registered events (`"plugin.event"`). */
    fun registeredEvents(): Set<String> = events.keys.toSet()

    // --- Extension lookups ----------------------------------------------

    suspend fun dispatchAction(id: String, input: ActionInput): ActionResult {
        val handler = actions[id] ?: return ActionResult.Error("Action '$id' not found")
        return handler.execute(input)
    }

    fun getComponent(id: String): PluginComponent? = components[id]

    /** Ids de componentes registrados (`"plugin/componente"`). */
    fun registeredComponents(): Set<String> = components.keys.toSet()

    /** Registered components with the props they understand (for validation). */
    fun registeredComponentProps(): Map<String, List<String>> =
        components.mapValues { (_, component) -> component.propKeys }
    fun getFunction(id: String): PluginFunction? = functions[id]
    fun getValidator(id: String): PluginValidator? = validators[id]
    fun getAuthProvider(id: String): AuthProvider? = authProviders[id]
    fun getDataSource(id: String): DataSource? = dataSources[id]
}

fun interface ActionHandler {
    suspend fun execute(input: ActionInput): ActionResult
}

/**
 * Embeddable UI component provided by a plugin (F4).
 *
 * Unlike a plugin screen (a full navigation destination),
 * a component renders **inside** a generated screen (form or
 * detail), in the order declared in `fields:`. It receives static props from the
 * YAML and notifies interactions via `onEvent(event, value)`:
 *
 * - `palette/swatches` emits `onEvent("select", "#RRGGBB")` when a color is tapped.
 *
 * The host (generated screen) decides what to do with the event; by
 * convention, when `props` contains `field: <name>`, the value is written into
 * that form field (blocking validation when missing).
 */
interface PluginComponent {
    /** Id completo "plugin/componente" (p. ej. "palette/swatches"). */
    val id: String
    /** Prop keys it understands (for validation and docs). */
    val propKeys: List<String>
    @Composable
    fun render(props: Map<String, String>, onEvent: (event: String, value: String) -> Unit)
}
interface PluginFunction
interface PluginValidator
interface AuthProvider
interface DataSource

data class ActionInput(val params: Map<String, Any?> = emptyMap())
sealed class ActionResult {
    data class Success(val data: Map<String, Any?>) : ActionResult()
    data class Error(val message: String) : ActionResult()
}
