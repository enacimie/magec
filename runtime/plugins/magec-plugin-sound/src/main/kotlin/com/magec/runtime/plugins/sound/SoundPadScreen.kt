@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.sound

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch

/** Notas del pad, con su frecuencia calculada por [ToneSynth]. */
private val PAD_NOTES = listOf("C4", "D4", "E4", "F4", "G4", "A4", "B4", "C5")

/**
 * Pantalla del plugin sound: un pad de notas con forma de onda, duración y
 * adjustable volume, plus vibration and stop.
 */
@Composable
fun SoundPadScreen(navController: NavController, plugin: SoundPlugin) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var waveform by remember { mutableStateOf(ToneSynth.Waveform.SINE) }
    var durationMs by remember { mutableFloatStateOf(300f) }
    var volume by remember { mutableFloatStateOf(0.8f) }
    var status by remember { mutableStateOf("Toca una nota") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sonidos") },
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

            Text("Forma de onda", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToneSynth.Waveform.entries.forEach { option ->
                    val selected = option == waveform
                    val label = when (option) {
                        ToneSynth.Waveform.SINE -> "Senoidal"
                        ToneSynth.Waveform.SQUARE -> "Cuadrada"
                        ToneSynth.Waveform.TRIANGLE -> "Triangular"
                        ToneSynth.Waveform.SAWTOOTH -> "Sierra"
                    }
                    if (selected) {
                        Button(
                            onClick = { waveform = option },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "Forma de onda $label, seleccionada" },
                        ) { Text(label) }
                    } else {
                        OutlinedButton(
                            onClick = { waveform = option },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "Forma de onda $label" },
                        ) { Text(label) }
                    }
                }
            }

            Column {
                Text("Duración: ${durationMs.toInt()} ms", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = durationMs,
                    onValueChange = { durationMs = it },
                    valueRange = 50f..2000f,
                    modifier = Modifier.semantics { contentDescription = "Duración del tono en milisegundos" },
                )
            }

            Column {
                Text("Volumen: ${(volume * 100).toInt()} %", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = volume,
                    onValueChange = { volume = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.semantics { contentDescription = "Volumen del tono" },
                )
            }

            Text("Notas", style = MaterialTheme.typography.titleSmall)
            PAD_NOTES.chunked(4).forEach { rowNotes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowNotes.forEach { note ->
                        val frequency = ToneSynth.noteFrequency(note)
                        Button(
                            onClick = {
                                if (frequency == null) {
                                    status = "Nota $note no reconocida"
                                    return@Button
                                }
                                status = "Tocando $note (${frequency.toInt()} Hz)"
                                scope.launch {
                                    plugin.tone(
                                        frequency = frequency,
                                        durationMs = durationMs.toInt(),
                                        volume = volume,
                                        waveform = waveform,
                                    ).onFailure { error ->
                                        status = "Error"
                                        snackbarHostState.showSnackbar(error.message ?: "No se pudo tocar el tono")
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription = "Nota $note" +
                                        (frequency?.let { ", ${it.toInt()} hercios" } ?: ", no disponible")
                                },
                        ) { Text(note) }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            plugin.vibrate().fold(
                                onSuccess = { status = "Vibración" },
                                onFailure = { error ->
                                    status = "Error"
                                    snackbarHostState.showSnackbar(error.message ?: "No se pudo vibrar")
                                },
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Vibrar" },
                ) { Text("Vibrar") }

                OutlinedButton(
                    onClick = {
                        plugin.stop()
                        status = "Detenido"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Detener sonido" },
                ) { Text("Detener") }
            }
        }
    }
}
