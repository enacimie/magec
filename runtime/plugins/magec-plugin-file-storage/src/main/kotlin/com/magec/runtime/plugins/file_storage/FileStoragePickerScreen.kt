@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.file_storage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch

/**
 * Pantalla del plugin file-storage: lista real del almacén privado, con
 * importación desde el selector del sistema, compartir y borrar.
 */
@Composable
fun FileStoragePickerScreen(navController: NavController, plugin: FileStoragePlugin) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var files by remember { mutableStateOf(plugin.files()) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                plugin.upload(uri.toString()).fold(
                    onSuccess = { info ->
                        files = plugin.files()
                        snackbarHostState.showSnackbar("Guardado ${info.name}")
                    },
                    onFailure = { error ->
                        snackbarHostState.showSnackbar(error.message ?: "No se pudo importar el fichero")
                    },
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        files = plugin.files()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ficheros") },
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Button(
                    onClick = { importLauncher.launch("*/*") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Importar fichero" },
                ) { Text("Importar fichero") }
            }

            item {
                Text(
                    text = if (files.isEmpty()) {
                        "El almacén está vacío"
                    } else {
                        "${files.size} fichero(s) · ${FileStorageSupport.formatSize(files.sumOf { it.bytes })}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "Ficheros almacenados"
                    },
                )
            }

            items(files) { info ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription =
                                    "${info.name}, ${FileStorageSupport.formatSize(info.bytes)}"
                            },
                    ) {
                        Text(info.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${FileStorageSupport.formatSize(info.bytes)} · ${info.mimeType}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    val intent = plugin.shareIntentFor(info.name)
                                    if (intent == null) {
                                        scope.launch { snackbarHostState.showSnackbar("El fichero ya no existe") }
                                    } else {
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent.createChooser(intent, "Compartir")
                                            )
                                        }.onFailure { error ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    error.message ?: "No se pudo compartir"
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Compartir ${info.name}" },
                            ) { Text("Compartir") }

                            TextButton(
                                onClick = {
                                    scope.launch {
                                        plugin.delete(info.name).fold(
                                            onSuccess = { deleted ->
                                                files = plugin.files()
                                                snackbarHostState.showSnackbar(
                                                    if (deleted) "Borrado ${info.name}" else "No se encontró"
                                                )
                                            },
                                            onFailure = { error ->
                                                snackbarHostState.showSnackbar(
                                                    error.message ?: "No se pudo borrar"
                                                )
                                            },
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Borrar ${info.name}" },
                            ) { Text("Borrar") }
                        }
                    }
                }
            }
        }
    }
}
