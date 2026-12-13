@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.speech

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Dictation screen: asks for the microphone permission if missing, listens with
 * live partial transcriptions and shows the result with its confidence.
 */
@Composable
fun SpeechListenScreen(navController: NavController, plugin: SpeechPlugin) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var serviceAvailable by remember { mutableStateOf(true) }
    var listening by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var outcome by remember { mutableStateOf<SpeechSupport.RecognitionOutcome?>(null) }
    var status by remember { mutableStateOf("Pulsa el micrófono y habla") }
    var job by remember { mutableStateOf<Job?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        status = if (granted) "Permiso concedido: pulsa el micrófono" else "Sin permiso de micrófono no se puede dictar"
    }

    LaunchedEffect(Unit) {
        serviceAvailable = plugin.availability(context).first
        if (!serviceAvailable) {
            status = "Este dispositivo no tiene servicio de reconocimiento de voz"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dictado") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = status,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = status
                },
            )

            if (!serviceAvailable) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Instala un servicio de reconocimiento de voz (por ejemplo la app de Google) " +
                            "para poder dictar en este dispositivo.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (!hasPermission) {
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Conceder permiso de micrófono" },
                ) { Text("Conceder permiso de micrófono") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (listening) {
                            job?.cancel()
                            job = null
                            listening = false
                            status = "Escucha cancelada"
                            return@Button
                        }
                        partial = ""
                        outcome = null
                        listening = true
                        status = "Escuchando…"
                        job = scope.launch {
                            plugin.listen(context = context, onPartial = { text -> partial = text })
                                .onSuccess { result ->
                                    outcome = result
                                    // P11: the dictation is made available for
                                    // `resultField` when returning from this screen.
                                    com.magec.runtime.plugin.PluginResults.put("speech/listen", result.text)
                                    status = "Reconocido: ${result.text}"
                                }
                                .onFailure { error ->
                                    status = "Error"
                                    snackbarHostState.showSnackbar(
                                        error.message ?: "No se ha podido reconocer la voz"
                                    )
                                }
                            listening = false
                        }
                    },
                    enabled = serviceAvailable && hasPermission,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = if (listening) "Detener escucha" else "Escuchar"
                        },
                ) {
                    if (listening) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator()
                            Text("Detener")
                        }
                    } else {
                        Text("Escuchar")
                    }
                }

                if (outcome != null || partial.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            outcome = null
                            partial = ""
                            status = "Listo para dictar"
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Limpiar transcripción" },
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null)
                    }
                }
            }

            if (partial.isNotEmpty() && outcome == null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Parcial", style = MaterialTheme.typography.titleSmall)
                        Text(partial, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            outcome?.let { result ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .padding(12.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Transcripción: ${result.text}" +
                                    (result.confidence?.let { ", confianza ${(it * 100).toInt()} por ciento" } ?: "")
                            },
                    ) {
                        Text("Resultado", style = MaterialTheme.typography.titleSmall)
                        Text(result.text, style = MaterialTheme.typography.bodyLarge)
                        val confidence = SpeechSupport.formatConfidence(result.confidence)
                        if (confidence.isNotEmpty()) {
                            Text("Confianza: $confidence", style = MaterialTheme.typography.bodySmall)
                        }
                        if (result.alternatives.size > 1) {
                            Text(
                                "Alternativas: ${result.alternatives.joinToString(" · ")}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
