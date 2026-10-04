# Diseño: MiniAppVideo

## Visión general

El MiniAppVideo es el componente que gestiona los vídeos de las mini-apps. Proporciona reproducción de vídeo con controles personalizados.

## Responsabilidades

1. **Renderizar** vídeos definidos en YAML
2. **Reproducir** vídeos con controles
3. **Gestionar** estado de reproducción
4. **Manejar** errores de reproducción

## Arquitectura

```
MiniAppVideo
├── VideoRenderer (renderizador de vídeos)
├── VideoPlayer (reproductor de vídeo)
├── VideoController (gestor de reproducción)
└── VideoErrorHandler (manejador de errores)
```

## Flujo de vídeo

```
1. MiniAppVideo.render(url, config)
   └── VideoRenderer.render(url, config)
       └── Mostrar reproductor
       └── Cargar vídeo
       └── Retornar VideoView
   
2. MiniAppVideo.play()
   └── VideoController.play()
       └── Iniciar reproducción
       └── Actualizar estado
   
3. MiniAppVideo.pause()
   └── VideoController.pause()
       └── Pausar reproducción
       └── Actualizar estado
```

## Componentes

### MiniAppVideo

```kotlin
class MiniAppVideo(
    private val renderer: VideoRenderer,
    private val player: VideoPlayer,
    private val controller: VideoController,
    private val errorHandler: VideoErrorHandler
) {
    /**
     * Renderiza un vídeo.
     */
    @Composable
    fun Render(url: String, config: VideoConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Reproduce el vídeo.
     */
    fun play() {
        controller.play()
    }
    
    /**
     * Pausa el vídeo.
     */
    fun pause() {
        controller.pause()
    }
    
    /**
     * Busca una posición en el vídeo.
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

data class VideoConfig(
    val autoplay: Boolean = false,
    val loop: Boolean = false,
    val showControls: Boolean = true,
    val modifier: Modifier = Modifier
)
```

### VideoRenderer

```kotlin
class VideoRenderer {
    
    @Composable
    fun Render(url: String, config: VideoConfig?) {
        var isLoading by remember { mutableStateOf(true) }
        var isError by remember { mutableStateOf(false) }
        var isPlaying by remember { mutableStateOf(false) }
        
        Box(
            modifier = config?.modifier ?: Modifier,
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator()
                }
                isError -> {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error loading video",
                        modifier = Modifier.size(48.dp)
                    )
                }
                else -> {
                    // Renderizar reproductor de vídeo
                    AndroidView(
                        factory = { context ->
                            VideoView(context).apply {
                                setVideoURI(Uri.parse(url))
                                setOnPreparedListener { mp ->
                                    isLoading = false
                                    if (config?.autoplay == true) {
                                        mp.start()
                                        isPlaying = true
                                    }
                                }
                                setOnErrorListener { _, _, _ ->
                                    isError = true
                                    true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    
                    // Controles
                    if (config?.showControls == true) {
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
                    }
                }
            }
        }
    }
}
```

### VideoPlayer

```kotlin
class VideoPlayer {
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

### VideoController

```kotlin
class VideoController(
    private val player: VideoPlayer
) {
    fun play() {
        player.play()
    }
    
    fun pause() {
        player.pause()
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

### VideoErrorHandler

```kotlin
class VideoErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("network") -> "Network error. Please check your connection."
            error.contains("not_found") -> "Video not found."
            error.contains("format") -> "Unsupported video format."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun VideoScreen(
    viewModel: VideoViewModel = koinViewModel()
) {
    val videos by viewModel.videos.collectAsState()
    
    LazyColumn {
        items(videos) { video ->
            MiniAppVideo.Render(video.url)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class VideoException(message: String) : Exception(message) {
    class PlaybackFailed(message: String) : VideoException(message)
    class InvalidUrl(message: String) : VideoException(message)
    class FormatNotSupported(message: String) : VideoException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Carga:** < 2s
- **Reproducción:** < 100ms

### Optimizaciones

1. **Caché de vídeos** — vídeos en memoria
2. **Streaming** — reproducción progresiva
3. **Controles eficientes** — controles optimizados

## Seguridad

1. **Validación de URL** — URL válida
2. **Límite de tamaño** — vídeos < 100MB
3. **HTTPS** — solo conexiones seguras

## Próximos pasos

1. Implementar `MiniAppVideo`
2. Implementar `VideoRenderer`
3. Implementar `VideoPlayer`
4. Implementar `VideoController`
5. Implementar `VideoErrorHandler`
6. Tests unitarios
