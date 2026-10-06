@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.media

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pantalla del plugin media: superficie de vídeo, controles de reproducción,
 * barra de posición y estado en vivo. La fuente puede venir por `params` o
 * pegarse en la pantalla.
 */
@Composable
fun MediaPlayerScreen(
    navController: NavController,
    plugin: MediaPlugin,
    initialSource: String,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var source by remember { mutableStateOf(initialSource) }
    var state by remember { mutableStateOf(plugin.state()) }
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }

    // El reproductor vive en el plugin; la pantalla solo refleja su estado.
    LaunchedEffect(Unit) {
        while (isActive) {
            if (!dragging) state = plugin.state()
            delay(500)
        }
    }

    DisposableEffect(Unit) {
        onDispose { plugin.attachSurface(null) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reproductor") },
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
            AndroidView(
                factory = { context ->
                    SurfaceView(context).apply {
                        holder.addCallback(
                            object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    plugin.attachSurface(holder.surface)
                                }

                                override fun surfaceChanged(
                                    holder: SurfaceHolder,
                                    format: Int,
                                    width: Int,
                                    height: Int,
                                ) = Unit

                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    plugin.attachSurface(null)
                                }
                            }
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .semantics { contentDescription = "Superficie de vídeo" },
            )

            OutlinedTextField(
                value = source,
                onValueChange = { source = it },
                label = { Text("Fuente (URL o ruta)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Fuente del medio" },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val current = source.trim()
                        if (current.isEmpty()) {
                            scope.launch { snackbarHostState.showSnackbar("Escribe una URL o ruta") }
                        } else {
                            scope.launch {
                                plugin.play(current).onFailure { error ->
                                    snackbarHostState.showSnackbar(error.message ?: "No se pudo reproducir")
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Reproducir" },
                ) { Text("Reproducir") }

                OutlinedButton(
                    onClick = {
                        if (state.playing) plugin.pause() else plugin.resume()
                        state = plugin.state()
                    },
                    enabled = state.prepared,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = if (state.playing) "Pausar" else "Reanudar"
                        },
                ) { Text(if (state.playing) "Pausar" else "Reanudar") }

                OutlinedButton(
                    onClick = {
                        plugin.stop()
                        state = plugin.state()
                    },
                    enabled = state.prepared,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Detener" },
                ) { Text("Detener") }
            }

            val duration = state.durationMs.coerceAtLeast(0)
            val position = if (dragging) dragPosition.toInt() else state.positionMs.coerceAtLeast(0)
            Slider(
                value = if (duration > 0) position.toFloat() else 0f,
                onValueChange = {
                    dragging = true
                    dragPosition = it
                },
                onValueChangeFinished = {
                    plugin.seekTo(dragPosition.toInt())
                    dragging = false
                    state = plugin.state()
                },
                valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                enabled = duration > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Posición de reproducción" },
            )

            Text(
                text = "${MediaSupport.formatTime(position)} / ${MediaSupport.formatTime(duration)}",
                style = MaterialTheme.typography.bodyMedium,
            )

            Text(
                text = when {
                    state.error != null -> state.error!!
                    state.source == null -> "Sin medio cargado"
                    state.playing -> "Reproduciendo ${MediaSupport.displayName(state.source!!)}"
                    state.prepared -> "En pausa"
                    else -> "Detenido"
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "Estado del reproductor"
                },
            )
        }
    }
}
