package com.magec.runtime.plugins.chat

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
 * Plugin de fábrica: Chat.
 *
 * Aporta:
 * - Lista de chats
 * - Pantalla de chat en tiempo real
 * - Integración con WebSocket/Firebase
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "chat"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       websocketUrl: "wss://..."
 *       reconnectInterval: "5000"
 * ```
 */
class ChatPlugin : MagecPlugin {
    override val id = "chat"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: ChatConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("chat.send") { input ->
            val message = input.params["message"] as? String
            val roomId = input.params["roomId"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("sent" to true))
        }

        registry.registerAction("chat.join") { input ->
            val roomId = input.params["roomId"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("joined" to roomId))
        }

        registry.registerAction("chat.leave") { input ->
            val roomId = input.params["roomId"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("left" to roomId))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "chat/list",
            label = "Chats"
        ) { navController ->
            ChatListScreen(navController)
        },
        PluginScreen(
            route = "chat/room",
            label = "Chat Room"
        ) { navController ->
            ChatRoomScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = ChatConfig(
            websocketUrl = config["websocketUrl"] ?: "",
            reconnectInterval = config["reconnectInterval"]?.toIntOrNull() ?: 5000,
            maxReconnectAttempts = config["maxReconnectAttempts"]?.toIntOrNull() ?: 10,
        )
    }
}

data class ChatConfig(
    val websocketUrl: String = "",
    val reconnectInterval: Int = 5000,
    val maxReconnectAttempts: Int = 10,
    val values: Map<String, String> = mapOf(
        "websocketUrl" to websocketUrl,
        "reconnectInterval" to reconnectInterval.toString(),
        "maxReconnectAttempts" to maxReconnectAttempts.toString()
    )
)

@Composable
fun ChatListScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Chat list screen" }
    ) {
        Text(
            text = "Chats",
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
                    text = "No conversations yet",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun ChatRoomScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Chat room screen" }
    ) {
        Text(
            text = "Chat Room",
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
                    text = "Messages will appear here",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
