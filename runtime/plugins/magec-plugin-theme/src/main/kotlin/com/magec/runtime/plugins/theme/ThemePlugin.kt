@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.theme

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import com.magec.runtime.theme.DarkModePreference
import com.magec.runtime.theme.ThemeManager
import org.koin.java.KoinJavaComponent

/**
 * Plugin de fábrica: tema claro/oscuro real.
 *
 * El tema generado lee [ThemeManager]: cambiar la preferencia aquí recompone
 * **toda la app** al instante y persiste entre arranques. El `defaultTheme`
 * de app.yaml se aplica solo si el usuario no ha elegido todavía.
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: theme
 *     version: "1.0.0"
 *     config: {defaultTheme: "dark"}
 * ```
 *
 * Acciones:
 * - `theme.set` (`theme`: light|dark|system) → `{theme}`
 * - `theme.get` → `{theme}`
 *
 * Pantalla: `type: plugin`, `plugin: theme`, `screen: settings`.
 */
class ThemePlugin : MagecPlugin {
    override val id = "theme"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var defaultTheme: DarkModePreference? = null

    override fun configure(config: Map<String, String>) {
        this.pluginConfig = PluginConfigImpl(config)
        this.defaultTheme = DarkModePreference.parse(config["defaultTheme"])
        defaultTheme?.let { preference ->
            runCatching { ThemeManager.applyDefault(context(), preference) }
        }
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("theme.set") { input ->
            val preference = DarkModePreference.parse(
                input.params["theme"]?.toString() ?: input.params["mode"]?.toString()
            )
            if (preference == null) {
                ActionResult.Error("theme.set requires 'theme' (light|dark|system)")
            } else {
                ThemeManager.setDarkMode(context(), preference)
                ActionResult.Success(mapOf("theme" to preference.id))
            }
        }

        registry.registerAction("theme.get") {
            ThemeManager.initialize(context())
            ActionResult.Success(mapOf("theme" to ThemeManager.currentId()))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "theme/settings",
            label = "Tema",
        ) { navController: NavController -> ThemeSettingsScreen(navController, this) },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    fun setTheme(preference: DarkModePreference) {
        ThemeManager.setDarkMode(context(), preference)
    }

    fun currentTheme(): DarkModePreference = ThemeManager.preference.value

    val hasAppDefault: Boolean get() = defaultTheme != null

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()
}

/**
 * Pantalla del plugin theme: selector real de tema; el cambio se ve al
 * instante en toda la app.
 */
@Composable
fun ThemeSettingsScreen(navController: NavController, plugin: ThemePlugin) {
    LaunchedEffect(Unit) {
        // Asegura la lectura de la preferencia persistida al abrir la pantalla.
        runCatching { plugin.currentTheme() }
    }
    val current = plugin.currentTheme()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tema") },
                navigationIcon = {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.semantics { contentDescription = "Volver" },
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "El cambio se aplica a toda la app al instante y se recuerda.",
                style = MaterialTheme.typography.bodyMedium,
            )

            val options = listOf(
                DarkModePreference.NEVER to "Claro",
                DarkModePreference.ALWAYS to "Oscuro",
                DarkModePreference.SYSTEM to "Seguir al sistema",
            )

            options.forEach { (preference, label) ->
                val selected = preference == current
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected,
                                onClick = { plugin.setTheme(preference) },
                            )
                            .padding(12.dp)
                            .semantics {
                                contentDescription = "Tema $label" + if (selected) ", seleccionado" else ""
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(selected = selected, onClick = { plugin.setTheme(preference) })
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
