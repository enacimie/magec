package com.magec.runtime.plugins.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import com.magec.runtime.theme.ThemeManager

/**
 * Plugin de fábrica: Temas.
 *
 * Aporta:
 * - Selector de tema (claro/oscuro/sistema)
 * - Color dinámico (Material You)
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "theme"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       dynamicColor: "true"
 *       defaultTheme: "system"
 * ```
 */
class ThemePlugin : MagecPlugin {
    override val id = "theme"
    override val version = "1.0.0"
    override val enabledByDefault = true

    /**
     * Dependencia resuelta vía Koin: los plugins de fábrica siempre se
     * construyen sin argumentos (el generador emite `ThemePlugin()`).
     */
    private val themeManager: ThemeManager
        get() = org.koin.java.KoinJavaComponent.getKoin().get()

    private var config: ThemeConfig? = null

    override fun register(registry: PluginRegistry) {
        // Registrar acciones del plugin
        registry.registerAction("theme.set") { input ->
            val theme = input.params["theme"] as? String
            if (theme != null) {
                themeManager.setDarkMode(theme.toDarkModePreference())
                com.magec.runtime.plugin.ActionResult.Success(mapOf("theme" to theme))
            } else {
                com.magec.runtime.plugin.ActionResult.Error("Theme parameter required")
            }
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "theme/settings",
            label = "Theme Settings"
        ) { navController ->
            ThemeSettingsScreen(navController, themeManager)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = ThemeConfig(
            dynamicColor = config["dynamicColor"]?.toBooleanStrictOrNull() ?: true,
            defaultTheme = config["defaultTheme"] ?: "system",
        )
        // Apply the configured default theme immediately so the setting
        // takes effect even before the user opens Theme Settings.
        this.config?.defaultTheme?.let { themeManager.setDarkMode(it.toDarkModePreference()) }
    }
}

/**
 * Convierte un identificador de tema ("light"/"dark"/"system") a la
 * preferencia real del ThemeManager.
 */
internal fun String.toDarkModePreference(): com.magec.runtime.theme.DarkModePreference {
    return when (this) {
        "light" -> com.magec.runtime.theme.DarkModePreference.NEVER
        "dark" -> com.magec.runtime.theme.DarkModePreference.ALWAYS
        else -> com.magec.runtime.theme.DarkModePreference.SYSTEM
    }
}

/**
 * Convierte la preferencia real del ThemeManager a su identificador.
 */
internal fun com.magec.runtime.theme.DarkModePreference.toThemeId(): String {
    return when (this) {
        com.magec.runtime.theme.DarkModePreference.NEVER -> "light"
        com.magec.runtime.theme.DarkModePreference.ALWAYS -> "dark"
        com.magec.runtime.theme.DarkModePreference.SYSTEM -> "system"
    }
}

data class ThemeConfig(
    val dynamicColor: Boolean = true,
    val defaultTheme: String = "system",
    val values: Map<String, String> = mapOf(
        "dynamicColor" to dynamicColor.toString(),
        "defaultTheme" to defaultTheme
    )
)

@Composable
fun ThemeSettingsScreen(navController: NavController, themeManager: ThemeManager) {
    val currentPreference = themeManager.darkModePreference
    val currentTheme = currentPreference.toThemeId()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Theme settings screen" }
    ) {
        Text(
            text = "Theme Settings",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                ThemeOption(
                    label = "Light",
                    selected = currentTheme == "light",
                    onClick = { themeManager.setDarkMode("light".toDarkModePreference()) }
                )
                ThemeOption(
                    label = "Dark",
                    selected = currentTheme == "dark",
                    onClick = { themeManager.setDarkMode("dark".toDarkModePreference()) }
                )
                ThemeOption(
                    label = "System",
                    selected = currentTheme == "system",
                    onClick = { themeManager.setDarkMode("system".toDarkModePreference()) }
                )
            }
        }
    }
}

@Composable
private fun ThemeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick
            )
            .padding(vertical = 8.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
