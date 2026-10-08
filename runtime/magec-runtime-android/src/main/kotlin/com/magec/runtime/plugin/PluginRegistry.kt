package com.magec.runtime.plugin

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Registro central de plugins de fábrica.
 *
 * Gestiona:
 * - Plugins compilados en el APK (activables/desactivables)
 * - Acciones, componentes, funciones, validadores, auth providers, data sources
 * - Estado de activación de cada plugin
 */
class PluginRegistry {
    // Concurrentes: `register*` corre en el arranque y `dispatchAction`/
    // `getEvent` se leen desde cualquier hilo (collectors de eventos,
    // corrutinas de pantallas). Un HashMap plano se corrompe con escrituras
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
     * Registra un plugin de fábrica.
     * Se llama al arrancar la app.
     */
    fun registerPlugin(plugin: MagecPlugin) {
        plugins[plugin.id] = plugin
        plugin.register(this)
        if (plugin.enabledByDefault) {
            _activePlugins.update { it + plugin.id }
        }
    }

    /**
     * Activa un plugin en runtime.
     */
    fun enablePlugin(pluginId: String) {
        if (plugins.containsKey(pluginId)) {
            _activePlugins.update { it + pluginId }
        }
    }

    /**
     * Desactiva un plugin en runtime.
     */
    fun disablePlugin(pluginId: String) {
        _activePlugins.update { it - pluginId }
    }

    /**
     * Verifica si un plugin está activo.
     */
    fun isActive(pluginId: String): Boolean = _activePlugins.value.contains(pluginId)

    /**
     * Obtiene un plugin registrado.
     */
    fun getPlugin(pluginId: String): MagecPlugin? = plugins[pluginId]

    /**
     * Todos los plugins registrados.
     */
    fun registeredPlugins(): Map<String, MagecPlugin> = plugins.toMap()

    /**
     * Libera los recursos de todos los plugins registrados.
     *
     * Cada plugin corre aislado: el que falle no impide al resto y su
     * motivo se devuelve en la lista (vacía si todo fue bien). Nunca
     * lanza. Idempotente: los plugins recrean sus lazy al reutilizarse.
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
     * Ids de los plugins compilados en esta app (registrados).
     *
     * Es la lista contra la que se verifican las mini-apps: una mini-app
     * que declare capacidades que el anfitrión no tiene no se instala.
     */
    fun registeredIds(): Set<String> = plugins.keys.toSet()

    /**
     * Pantallas de todos los plugins activos.
     */
    fun activeScreens(): List<PluginScreen> {
        return _activePlugins.value.mapNotNull { plugins[it] }
            .flatMap { it.screens() }
    }

    /**
     * Pantalla concreta de un plugin activo, por id de pantalla (el último
     * segmento de la ruta o la ruta completa). Null si el plugin no está
     * activo o la pantalla no existe — el llamador decide cómo informar.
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
     * Registra un flujo de eventos (`"tts.done"`, `"sensors.motion"`…).
     * El mapa es plano (mismas claves que las acciones) para que `${event.x}`
     * funcione igual que `${result.x}`.
     */
    fun registerEvent(id: String, flow: Flow<Map<String, Any?>>) { events[id] = flow }

    /** Flujo de un evento, o null si ningún plugin lo registró. */
    fun getEvent(id: String): Flow<Map<String, Any?>>? = events[id]

    /** Ids de eventos registrados (`"plugin.evento"`). */
    fun registeredEvents(): Set<String> = events.keys.toSet()

    // ─── Obtención de extensiones ────────────────────────────────────────────

    suspend fun dispatchAction(id: String, input: ActionInput): ActionResult {
        val handler = actions[id] ?: return ActionResult.Error("Action '$id' not found")
        return handler.execute(input)
    }

    fun getComponent(id: String): PluginComponent? = components[id]

    /** Ids de componentes registrados (`"plugin/componente"`). */
    fun registeredComponents(): Set<String> = components.keys.toSet()

    /** Componentes registrados con las props que entienden (para validación). */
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
 * Componente UI embebible aportado por un plugin (F4).
 *
 * A diferencia de una pantalla de plugin (destino de navegación completo),
 * un componente se renderiza **dentro** de una pantalla generada (form o
 * detail), en el orden declarado en `fields:`. Recibe props estáticas del
 * YAML y notifica interacciones con `onEvent(evento, valor)`:
 *
 * - `palette/swatches` emite `onEvent("select", "#RRGGBB")` al tocar un color.
 *
 * El anfitrión (pantalla generada) decide qué hacer con el evento; por
 * convenio, si `props` contiene `field: <nombre>`, el valor se escribe en
 * ese campo del formulario (validación bloqueante si falta).
 */
interface PluginComponent {
    /** Id completo "plugin/componente" (p. ej. "palette/swatches"). */
    val id: String
    /** Claves de props que entiende (para validación y docs). */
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
