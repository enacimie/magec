package com.magec.runtime.plugins.push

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
 * Plugin de fábrica: Notificaciones push.
 *
 * Aporta:
 * - Configuración de notificaciones
 * - Canales de notificación
 * - Integración con FCM/OneSignal
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "push"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       provider: "fcm"
 *       defaultChannel: "general"
 * ```
 */
class PushPlugin : MagecPlugin {
    override val id = "push"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PushConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("push.subscribe") { input ->
            val topic = input.params["topic"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("subscribed" to topic))
        }

        registry.registerAction("push.unsubscribe") { input ->
            val topic = input.params["topic"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("unsubscribed" to topic))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "push/settings",
            label = "Notification Settings"
        ) { navController ->
            PushSettingsScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = PushConfig(
            provider = config["provider"] ?: "fcm",
            defaultChannel = config["defaultChannel"] ?: "general",
        )
    }
}

data class PushConfig(
    val provider: String = "fcm",
    val defaultChannel: String = "general",
    val values: Map<String, String> = mapOf(
        "provider" to provider,
        "defaultChannel" to defaultChannel
    )
)

@Composable
fun PushSettingsScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Notification settings screen" }
    ) {
        Text(
            text = "Notification Settings",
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
                    text = "Enable Notifications",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Receive push notifications",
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
                    text = "Channels",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "General, Promotions, Updates",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
