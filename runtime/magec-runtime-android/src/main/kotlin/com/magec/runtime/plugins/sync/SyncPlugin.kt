package com.magec.runtime.plugins.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

/**
 * Plugin de fábrica: Sincronización.
 *
 * Aporta:
 * - Estado de sincronización
 * - Sincronización manual
 * - Resolución de conflictos
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "sync"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       syncInterval: "300"
 *       conflictResolution: "last-write-wins"
 * ```
 */
class SyncPlugin : MagecPlugin {
    override val id = "sync"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: SyncConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("sync.now") { input ->
            com.magec.runtime.plugin.ActionResult.Success(mapOf("status" to "syncing"))
        }

        registry.registerAction("sync.push") { input ->
            com.magec.runtime.plugin.ActionResult.Success(mapOf("pushed" to 0))
        }

        registry.registerAction("sync.pull") { input ->
            com.magec.runtime.plugin.ActionResult.Success(mapOf("pulled" to 0))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "sync/status",
            label = "Sync Status"
        ) { navController ->
            SyncStatusScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = SyncConfig(
            syncInterval = config["syncInterval"]?.toIntOrNull() ?: 300,
            conflictResolution = config["conflictResolution"] ?: "last-write-wins",
        )
    }
}

data class SyncConfig(
    val syncInterval: Int = 300,
    val conflictResolution: String = "last-write-wins",
    val values: Map<String, String> = mapOf(
        "syncInterval" to syncInterval.toString(),
        "conflictResolution" to conflictResolution
    )
)

@Composable
fun SyncStatusScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Sync status screen" }
    ) {
        Text(
            text = "Sync Status",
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
                    text = "Last sync: Never",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Pending changes: 0",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Button(
            onClick = { /* Sync now */ },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Text("Sync Now")
        }
    }
}
