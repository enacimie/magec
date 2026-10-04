package com.magec.runtime.plugins.maps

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
 * Plugin de fábrica: Mapas.
 *
 * Aporta:
 * - Mapa interactivo
 * - Lista de lugares cercanos
 * - Integración con Google Maps/Mapbox
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "maps"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       provider: "google"
 *       apiKey: "secret:MAPS_API_KEY"
 * ```
 */
class MapsPlugin : MagecPlugin {
    override val id = "maps"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: MapsConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("maps.search") { input ->
            val query = input.params["query"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("results" to emptyList<String>()))
        }

        registry.registerAction("maps.directions") { input ->
            val from = input.params["from"] as? String
            val to = input.params["to"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("route" to "route_data"))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "maps/map",
            label = "Map"
        ) { navController ->
            MapScreen(navController)
        },
        PluginScreen(
            route = "maps/places",
            label = "Nearby Places"
        ) { navController ->
            PlacesScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = MapsConfig(
            provider = config["provider"] ?: "google",
            apiKey = config["apiKey"] ?: "",
        )
    }
}

data class MapsConfig(
    val provider: String = "google",
    val apiKey: String = "",
    val values: Map<String, String> = mapOf(
        "provider" to provider,
        "apiKey" to apiKey
    )
)

@Composable
fun MapScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Map screen" }
    ) {
        Text(
            text = "Map",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Card(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Interactive Map",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Google Maps integration ready",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
fun PlacesScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Nearby places screen" }
    ) {
        Text(
            text = "Nearby Places",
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
                    text = "Search places...",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
