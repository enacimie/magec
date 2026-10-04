# Diseño: MiniAppAudio

## Visión general

El MiniAppAudio es el componente que gestiona el audio de las mini-apps. Proporciona reproducción de audio con controles personalizados.

## Responsabilidades

1. **Renderizar** reproductores de audio definidos en YAML
2. **Reproducir** audio con controles
3. **Gestionar** estado de reproducción
4. **Manejar** errores de reproducción

## Arquitectura

```
MiniAppAudio
├── AudioRenderer (renderizador de audio)
├── AudioPlayer (reproductor de audio)
├── AudioController (gestor de reproducción)
└── AudioErrorHandler (manejador de errores)
```

## Flujo de audio

```
1. MiniAppAudio.render(url, config)
   └── AudioRenderer.render(url, config)
       └── Mostrar reproductor
       └── Cargar audio
       └── Retornar AudioView
   
2. MiniAppAudio.play()
   └── AudioController.play()
       └── Iniciar reproducción
       └── Actualizar estado
   
3. MiniAppAudio.pause()
   └── AudioController.pause()
       └── Pausar reproducción
       └── Actualizar estado
```

## Componentes

### MiniAppAudio

```kotlin
class MiniAppAudio(
    private val renderer: AudioRenderer,
    private val player: AudioPlayer,
    private val controller: AudioController,
    private val errorHandler: AudioErrorHandler
) {
    /**
     * Renderiza un reproductor de audio.
     */
    @Composable
    fun Render(url: String, config: AudioConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Reproduce el audio.
     */
    fun play() {
        controller.play()
    }
    
    /**
     * Pausa el audio.
     */
    fun pause() {
        controller.pause()
    }
    
    /**
     * Busca una posición en el audio.
     */
    fun seekTo(position: Long) {
        controller.seekTo(position)
    }
    
    /**
     * Obtiene la posición actual.
     */
    fun getCurrentPosition(): Long {
        return controller.getCurrentPosition()
    }
    
    /**
     * Obtiene la duración total.
     */
    fun getDuration(): Long {
        return controller.getDuration()
    }
    
    /**
     * Verifica si está reproduciendo.
     */
    fun isPlaying(): Boolean {
        return controller.isPlaying()
    }
    
    /**
     * Maneja un error de reproducción.
     */
    fun handleError(error: String): String {
        return errorHandler.handle(error)
    }
}

data class AudioConfig(
    val autoplay: Boolean = false,
    val loop: Boolean = false,
    val showControls: Boolean = true
)
```

### AudioRenderer

```kotlin
class AudioRenderer {
    
    @Composable
    fun Render(url: String, config: AudioConfig?) {
        var isLoading by remember { mutableStateOf(true) }
        var isError by remember { mutableStateOf(false) }
        var isPlaying by remember { mutableStateOf(false) }
        var currentPosition by remember { mutableStateOf(0L) }
        var duration by remember { mutableStateOf(0L) }
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Información del audio
            Text(
                text = "Audio Player",
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Barra de progreso
            if (duration > 0) {
                Slider(
                    value = currentPosition.toFloat(),
                    onValueChange = { currentPosition = it.toLong() },
                    valueRange = 0f..duration.toFloat()
                )
            }
            
            // Controles
            if (config?.showControls == true) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                // Pausar
                                isPlaying = false
                            } else {
                                // Reproducir
                                isPlaying = true
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play"
                        )
                    }
                    
                    IconButton(
                        onClick = { /* Detener */ }
                    ) {
                        Icon(Icons.Default.Stop, "Stop")
                    }
                }
            }
        }
    }
}
```

### AudioPlayer

```kotlin
class AudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    
    fun prepare(url: String) {
        mediaPlayer = MediaPlayer().apply {
            setDataSource(url)
            prepareAsync()
        }
    }
    
    fun play() {
        mediaPlayer?.start()
    }
    
    fun pause() {
        mediaPlayer?.pause()
    }
    
    fun stop() {
        mediaPlayer?.stop()
        mediaPlayer?.prepareAsync()
    }
    
    fun seekTo(position: Long) {
        mediaPlayer?.seekTo(position.toInt())
    }
    
    fun getCurrentPosition(): Long {
        return mediaPlayer?.currentPosition?.toLong() ?: 0
    }
    
    fun getDuration(): Long {
        return mediaPlayer?.duration?.toLong() ?: 0
    }
    
    fun isPlaying(): Boolean {
        return mediaPlayer?.isPlaying ?: false
    }
    
    fun release() {
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
```

### AudioController

```kotlin
class AudioController(
    private val player: AudioPlayer
) {
    fun play() {
        player.play()
    }
    
    fun pause() {
        player.pause()
    }
    
    fun stop() {
        player.stop()
    }
    
    fun seekTo(position: Long) {
        player.seekTo(position)
    }
    
    fun getCurrentPosition(): Long {
        return player.getCurrentPosition()
    }
    
    fun getDuration(): Long {
        return player.getDuration()
    }
    
    fun isPlaying(): Boolean {
        return player.isPlaying()
    }
}
```

### AudioErrorHandler

```kotlin
class AudioErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("network") -> "Network error. Please check your connection."
            error.contains("not_found") -> "Audio not found."
            error.contains("format") -> "Unsupported audio format."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun AudioScreen(
    viewModel: AudioViewModel = koinViewModel()
) {
    val audioUrl by viewModel.audioUrl.collectAsState()
    
    MiniAppAudio.Render(audioUrl)
}
```

## Manejo de errores

```kotlin
sealed class AudioException(message: String) : Exception(message) {
    class PlaybackFailed(message: String) : AudioException(message)
    class InvalidUrl(message: String) : AudioException(message)
    class FormatNotSupported(message: String) : AudioException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Carga:** < 2s
- **Reproducción:** < 100ms

### Optimizaciones

1. **Caché de audio** — audio en memoria
2. **Streaming** — reproducción progresiva
3. **Controles eficientes** — controles optimizados

## Seguridad

1. **Validación de URL** — URL válida
2. **Límite de tamaño** — audio < 50MB
3. **HTTPS** — solo conexiones seguras

## Próximos pasos

1. Implementar `MiniAppAudio`
2. Implementar `AudioRenderer`
3. Implementar `AudioPlayer`
4. Implementar `AudioController`
5. Implementar `AudioErrorHandler`
6. Tests unitarios
