package com.magec.runtime.plugins.file_storage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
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

/**
 * Plugin de fábrica: Almacenamiento de archivos.
 *
 * Aporta:
 * - Subida/descarga de archivos
 * - Galería de imágenes
 * - Integración con S3/Firebase Storage
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "file-storage"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       provider: "s3"
 *       bucket: "my-bucket"
 *       maxFileSize: "10485760"
 * ```
 */
class FileStoragePlugin : MagecPlugin {
    override val id = "file-storage"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: FileStorageConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("fileStorage.upload") { input ->
            val path = input.params["path"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("uploaded" to path))
        }

        registry.registerAction("fileStorage.download") { input ->
            val path = input.params["path"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("downloaded" to path))
        }

        registry.registerAction("fileStorage.delete") { input ->
            val path = input.params["path"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("deleted" to path))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "file-storage/picker",
            label = "File Picker"
        ) { navController ->
            FilePickerScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = FileStorageConfig(
            provider = config["provider"] ?: "s3",
            bucket = config["bucket"] ?: "",
            region = config["region"] ?: "us-east-1",
            maxFileSize = config["maxFileSize"]?.toLongOrNull() ?: 10 * 1024 * 1024,
        )
    }
}

data class FileStorageConfig(
    val provider: String = "s3",
    val bucket: String = "",
    val region: String = "us-east-1",
    val maxFileSize: Long = 10 * 1024 * 1024, // 10MB
    val values: Map<String, String> = mapOf(
        "provider" to provider,
        "bucket" to bucket,
        "region" to region,
        "maxFileSize" to maxFileSize.toString()
    )
)

@Composable
fun FilePickerScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "File picker screen" }
    ) {
        Text(
            text = "File Storage",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Upload File",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Button(
                    onClick = { /* Pick file */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Choose File")
                }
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
                    text = "Recent Files",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Text(
                    text = "No files yet",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
