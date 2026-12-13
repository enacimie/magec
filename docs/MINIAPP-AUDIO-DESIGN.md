# Design: MiniAppAudio

## Overview

The MiniAppAudio manages audio for mini-apps. It provides audio playback with controls custom.

## Responsibilities

1. **Render** audio players defined in YAML
2. **Play** audio with controls
3. **Manage** playback state
4. **Handle** playback errors

## Architecture

```
MiniAppAudio
├── AudioRenderer (audio renderer)
├── AudioPlayer (audio player)
├── AudioController (playback manager)
└── AudioErrorHandler (error handler)
```

## audio Flow

```
1. MiniAppAudio.render(url, config)
   └── AudioRenderer.render(url, config)
       └── Show player
       └── Load audio
       └── Return AudioView
   
2. MiniAppAudio.play()
   └── AudioController.play()
       └── Start playback
       └── Update state
   
3. MiniAppAudio.pause()
   └── AudioController.pause()
       └── Pause playback
       └── Update state
```

## Components

### MiniAppAudio

```kotlin
class MiniAppAudio(
    private val renderer: AudioRenderer,
    private val player: AudioPlayer,
    private val controller: AudioController,
    private val errorHandler: AudioErrorHandler
) {
    /**
     * Renders an audio player.
     */
    @Composable
    fun Render(url: String, config: AudioConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Plays audio.
     */
    fun play() {
        controller.play()
    }
    
    /**
     * Pauses audio.
     */
    fun pause() {
        controller.pause()
    }
    
    /**
     * Searches a position in audio.
     */
    fun seekTo(position: Long) {
        controller.seekTo(position)
    }
    
    /**
     * Returns the position current.
     */
    fun getCurrentPosition(): Long {
        return controller.getCurrentPosition()
    }
    
    /**
     * Returns the duration total.
     */
    fun getDuration(): Long {
        return controller.getDuration()
    }
    
    /**
     * Checks if is reproduciendo.
     */
    fun isPlaying(): Boolean {
        return controller.isPlaying()
    }
    
    /**
     * Handles a playback error.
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
            // audio Information
            Text(
                text = "Audio Player",
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // progress Bar
            if (duration > 0) {
                Slider(
                    value = currentPosition.toFloat(),
                    onValueChange = { currentPosition = it.toLong() },
                    valueRange = 0f..duration.toFloat()
                )
            }
            
            // Controls
            if (config?.showControls == true) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                // Pause
                                isPlaying = false
                            } else {
                                // Play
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
                        onClick = { /* Stop */ }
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

## UI integration

```kotlin
@Composable
fun AudioScreen(
    viewModel: AudioViewModel = koinViewModel()
) {
    val audioUrl by viewModel.audioUrl.collectAsState()
    
    MiniAppAudio.Render(audioUrl)
}
```

## Error handling

```kotlin
sealed class AudioException(message: String) : Exception(message) {
    class PlaybackFailed(message: String) : AudioException(message)
    class InvalidUrl(message: String) : AudioException(message)
    class FormatNotSupported(message: String) : AudioException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Loads:** < 2s
- **Playback:** < 100ms

### Optimizations

1. **audio cache** - audio in memory
2. **Streaming** - playback progresiva
3. **Controls eficientes** - controls optimizados

## Security

1. **URL validation** - URL valid
2. **size limit** - audio < 50MB
3. **HTTPS** - only conexiones safe

## Next steps

1. Implement `MiniAppAudio`
2. Implement `AudioRenderer`
3. Implement `AudioPlayer`
4. Implement `AudioController`
5. Implement `AudioErrorHandler`
6. Tests unitarios
