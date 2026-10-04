package com.magec.runtime.plugin

import androidx.compose.runtime.Composable
import androidx.navigation.NavController

/**
 * Interfaz base para plugins de fábrica.
 *
 * Un plugin de fábrica es un módulo compilado en el APK que aporta:
 * - UI prediseñada (pantallas y componentes)
 * - Lógica de negocio (servicios, repositorios)
 * - Integración con servicios externos
 * - Configuración declarativa en app.yaml
 *
 * El desarrollador solo declara `plugins: [payments]` en app.yaml
 * y obtiene toda la funcionalidad sin escribir código.
 */
interface MagecPlugin {
    /** Identificador único del plugin (ej: "payments", "analytics") */
    val id: String

    /** Versión del plugin (semver) */
    val version: String

    /**
     * Registra el plugin en el PluginRegistry.
     * Se llama al arrancar la app.
     */
    fun register(registry: PluginRegistry)

    /**
     * Pantallas que aporta el plugin.
     * Se registran en NavGraph automáticamente.
     */
    fun screens(): List<PluginScreen>

    /**
     * Configuración del plugin.
     * Puede ser null si no requiere configuración.
     */
    fun config(): PluginConfig?

    /**
     * Aplica la configuración declarativa de app.yaml.
     *
     * El generador emite `plugin.configure(mapOf("clave" to "valor", ...))`
     * con las claves tal cual se escriben en app.yaml; cada plugin
     * interpreta las que conoce y aplica valores por defecto al resto.
     * La implementación por defecto ignora la configuración.
     */
    fun configure(config: Map<String, String>) {}

    /**
     * Si el plugin está activo por defecto.
     * Se puede cambiar en runtime.
     */
    val enabledByDefault: Boolean get() = true
}

/**
 * Pantalla que aporta un plugin.
 */
data class PluginScreen(
    val route: String,
    val label: String,
    val composable: @Composable (navController: NavController) -> Unit
)

/**
 * Configuración de un plugin.
 */
interface PluginConfig {
    val values: Map<String, String>
}

/**
 * Implementación base de PluginConfig.
 */
data class PluginConfigImpl(
    override val values: Map<String, String>
) : PluginConfig
