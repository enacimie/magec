@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.i18n

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch

/**
 * Pantalla del plugin i18n: idioma real de la app (Android 13+) o aviso
 * honesto de la limitación en versiones anteriores.
 */
@Composable
fun I18nSettingsScreen(navController: NavController, plugin: I18nPlugin) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf(plugin.currentLanguage().orEmpty()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Idioma") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Idioma actual: ${current.ifEmpty { "el del sistema" }}",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { contentDescription = "Idioma actual de la app" },
            )

            if (!plugin.canSetLanguage()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Cambiar el idioma de la app necesita Android 13 o superior: es la única " +
                            "versión con API de idioma por app. En este dispositivo el cambio no es posible.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            plugin.languages().forEach { language ->
                val selected = current.startsWith(language, ignoreCase = true)
                if (selected) {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Idioma ${I18nSupport.displayName(language)}, actual" },
                    ) { Text("${I18nSupport.displayName(language)} (actual)") }
                } else {
                    OutlinedButton(
                        onClick = {
                            plugin.setLanguage(language).fold(
                                onSuccess = {
                                    current = plugin.currentLanguage().orEmpty()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Idioma cambiado a $language")
                                    }
                                },
                                onFailure = { error ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            error.message ?: "No se pudo cambiar el idioma"
                                        )
                                    }
                                },
                            )
                        },
                        enabled = plugin.canSetLanguage(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Cambiar al idioma ${I18nSupport.displayName(language)}" },
                    ) { Text(I18nSupport.displayName(language)) }
                }
            }

            Row {
                Text(
                    "Los textos de la app cambian si la app incluye traducciones para ese idioma; " +
                        "el sistema también traduce sus propios textos y formatos.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
