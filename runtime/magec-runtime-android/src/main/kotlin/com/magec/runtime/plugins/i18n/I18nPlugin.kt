package com.magec.runtime.plugins.i18n

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/**
 * Plugin de fábrica: Internacionalización.
 *
 * Aporta:
 * - Selector de idioma
 * - Soporte para múltiples idiomas
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "i18n"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       languages: "en,es,fr"
 *       defaultLanguage: "en"
 * ```
 */
class I18nPlugin : MagecPlugin {
    override val id = "i18n"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: I18nConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("i18n.setLanguage") { input ->
            val lang = input.params["language"] as? String
            if (lang != null) {
                com.magec.runtime.plugin.ActionResult.Success(mapOf("language" to lang))
            } else {
                com.magec.runtime.plugin.ActionResult.Error("Language parameter required")
            }
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "i18n/settings",
            label = "Language Settings"
        ) { navController ->
            LanguageSettingsScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = I18nConfig(
            languages = config["languages"]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: listOf("en", "es"),
            defaultLanguage = config["defaultLanguage"] ?: "en",
        )
    }
}

data class I18nConfig(
    val languages: List<String> = listOf("en", "es"),
    val defaultLanguage: String = "en",
    val values: Map<String, String> = mapOf(
        "languages" to languages.joinToString(","),
        "defaultLanguage" to defaultLanguage
    )
)

@Composable
fun LanguageSettingsScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Language settings screen" }
    ) {
        Text(
            text = "Language Settings",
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
                    text = "Select Language",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                listOf("English", "Español", "Français").forEach { lang ->
                    Text(
                        text = lang,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}
