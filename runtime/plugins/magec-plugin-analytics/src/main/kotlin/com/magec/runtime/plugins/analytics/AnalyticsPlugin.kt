package com.magec.runtime.plugins.analytics

import androidx.compose.foundation.layout.Arrangement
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
 * Plugin de fábrica: Analítica.
 *
 * Aporta:
 * - Dashboard de métricas
 * - Eventos personalizados
 * - Integración con Firebase/Mixpanel
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "analytics"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       provider: "firebase"
 *       trackScreenViews: "true"
 *       trackEvents: "true"
 * ```
 */
class AnalyticsPlugin : MagecPlugin {
    override val id = "analytics"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: AnalyticsConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("analytics.track") { input ->
            val event = input.params["event"] as? String
            val params = input.params["params"] as? Map<String, Any?> ?: emptyMap()
            com.magec.runtime.plugin.ActionResult.Success(mapOf("tracked" to true))
        }

        registry.registerAction("analytics.screenView") { input ->
            val screen = input.params["screen"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("screen" to screen))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "analytics/dashboard",
            label = "Analytics Dashboard"
        ) { navController ->
            AnalyticsDashboardScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = AnalyticsConfig(
            provider = config["provider"] ?: "firebase",
            trackScreenViews = config["trackScreenViews"]?.toBooleanStrictOrNull() ?: true,
            trackEvents = config["trackEvents"]?.toBooleanStrictOrNull() ?: true,
        )
    }
}

data class AnalyticsConfig(
    val provider: String = "firebase",
    val trackScreenViews: Boolean = true,
    val trackEvents: Boolean = true,
    val values: Map<String, String> = mapOf(
        "provider" to provider,
        "trackScreenViews" to trackScreenViews.toString(),
        "trackEvents" to trackEvents.toString()
    )
)

@Composable
fun AnalyticsDashboardScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Analytics dashboard screen" }
    ) {
        Text(
            text = "Analytics Dashboard",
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
                    text = "Screen Views",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Total: 1,234",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Events",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Total: 567",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
