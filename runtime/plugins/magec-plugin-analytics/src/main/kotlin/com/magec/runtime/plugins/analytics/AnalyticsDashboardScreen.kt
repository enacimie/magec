@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.analytics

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
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

/**
 * Dashboard of the analytics plugin: real data from the local store.
 */
@Composable
fun AnalyticsDashboardScreen(navController: NavController, plugin: AnalyticsPlugin) {
    var summary by remember { mutableStateOf(plugin.summary(recent = 10)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Analítica local") },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Eventos registrados", style = MaterialTheme.typography.titleSmall)
                        Text(
                            summary.total.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = "Total de eventos registrados"
                            },
                        )
                        Text(
                            "Almacén local en el dispositivo; no se envía nada fuera.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item {
                Text("Más frecuentes", style = MaterialTheme.typography.titleSmall)
            }

            if (summary.byName.isEmpty()) {
                item {
                    Text("Todavía no hay eventos.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                items(summary.byName) { (name, count) ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyLarge)
                            Text("$count", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            item {
                Text("Recientes", style = MaterialTheme.typography.titleSmall)
            }

            if (summary.recent.isEmpty()) {
                item { Text("Sin actividad reciente.", style = MaterialTheme.typography.bodyMedium) }
            } else {
                items(summary.recent) { event ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${event.name}, ${AnalyticsSupport.formatAge(event.at, System.currentTimeMillis())}"
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            if (event.kind == "screen") "Pantalla: ${event.name}" else event.name,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            AnalyticsSupport.formatAge(event.at, System.currentTimeMillis()),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        plugin.clear()
                        summary = plugin.summary(recent = 10)
                    },
                    enabled = summary.total > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Borrar todos los eventos locales" },
                ) { Text("Borrar datos locales") }
            }
        }
    }
}
