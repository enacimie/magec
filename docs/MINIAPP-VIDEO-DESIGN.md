# Design: MiniAppVideo

## Overview

The MiniAppVideo manages the videos for mini-apps. It provides video playback with controls custom.

## Responsibilities

1. **Render** videos defined in YAML
2. **Play** videos with controls
3. **Manage** playback state
4. **Handle** playback errors

## Architecture

```
MiniAppVideo
├── VideoRenderer (video renderer)
├── VideoPlayer (video player)
├── VideoController (playback manager)
└── VideoErrorHandler (error handler)
```

## video Flow

```
1. MiniAppVideo.render(url, config)
   └── VideoRenderer.render(url, config)
       └── Show player
       └── Load video
       └── Return VideoView
   
2. MiniAppVideo.play()
   └── VideoController.play()
       └── Start playback
       └── Update state
   
3. MiniAppVideo.pause()
   └── VideoController.pause()
       └── Pause playback
       └── Update state
```

## Components

### MiniAppVideo

```kotlin
class MiniAppVideo(
    private val renderer: VideoRenderer,
    private val player: VideoPlayer,
    private val controller: VideoController,
    private val errorHandler: VideoErrorHandler
) {
    /**
     * Renders a video.
     */
    @Composable
    fun Render(url: String, config: VideoConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Plays the video.
     */
    fun play() {
        controller.play()
    }
    
    /**
     * Pauses the video.
     */
    fun pause() {
        controller.pause()
    }
    
    /**
     * Searches a position in the video.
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
                    // Render video player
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
                    
                    // Controls
                    if (config?.showControls == true) {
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

## UI integration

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

## Error handling

```kotlin
sealed class VideoException(message: String) : Exception(message) {
    class PlaybackFailed(message: String) : VideoException(message)
    class InvalidUrl(message: String) : VideoException(message)
    class FormatNotSupported(message: String) : VideoException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Loads:** < 2s
- **Playback:** < 100ms

### Optimizations

1. **videos cache** - videos in memory
2. **Streaming** - playback progresiva
3. **Controls eficientes** - controls optimizados

## Security

1. **URL validation** - URL valid
2. **size limit** - videos < 100MB
3. **HTTPS** - only conexiones safe

## Next steps

1. Implement `MiniAppVideo`
2. Implement `VideoRenderer`
3. Implement `VideoPlayer`
4. Implement `VideoController`
5. Implement `VideoErrorHandler`
6. Tests unitarios
