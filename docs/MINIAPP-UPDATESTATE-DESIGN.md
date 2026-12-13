# Design: MiniAppUpdateState

## Overview

The MiniAppUpdateState manages the update states for mini-apps. It provides update indicators with progress and actions.

## Responsibilities

1. **Render** update states defined in YAML
2. **Show** update progress
3. **Manage** update downloads
4. **Notify** update changes

## Architecture

```
MiniAppUpdateState
├── UpdateStateRenderer (state renderer)
├── UpdateState (update state)
├── UpdateDownloader (update descargador)
└── UpdateStateNotifier (state notifier)
```

## Flow update state

```
1. MiniAppUpdateState.render(config)
   └── UpdateStateRenderer.render(config)
       └── Show update indicator
       └── Show progress
       └── Show action
       └── Return UpdateStateView
   
2. MiniAppUpdateState.download()
   └── UpdateDownloader.download()
       └── Download update
       └── Return Boolean
```

## Components

### MiniAppUpdateState

```kotlin
class MiniAppUpdateState(
    private val renderer: UpdateStateRenderer,
    private val state: UpdateState,
    private val downloader: UpdateDownloader,
    private val notifier: UpdateStateNotifier
) {
    /**
     * Renders an update state.
     */
    @Composable
    fun Render(config: UpdateStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Downloads the update.
     */
    suspend fun download(): Boolean {
        return downloader.download()
    }
    
    /**
     * Returns the update progress.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Sets the update progress.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Checks if the update is complete.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class UpdateStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
}
```

### UpdateStateRenderer

```kotlin
class UpdateStateRenderer {
    
    @Composable
    fun Render(config: UpdateStateConfig?) {
        val showProgress = config?.showProgress ?: true
        val showCancelButton = config?.showCancelButton ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Update available",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Progress
            if (showProgress) {
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { 0.5f },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "50%",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            // cancel Action
            if (showCancelButton) {
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    onClick = { /* Cancel */ }
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}
```

### UpdateState

```kotlin
class UpdateState {
    private var progress: Float = 0f
    
    fun setProgress(progress: Float) {
        this.progress = progress.coerceIn(0f, 1f)
    }
    
    fun getProgress(): Float {
        return progress
    }
    
    fun isComplete(): Boolean {
        return progress >= 1f
    }
}
```

### UpdateDownloader

```kotlin
class UpdateDownloader(
    private val httpClient: HttpClient
) {
    suspend fun download(): Boolean {
        // Download update
        return true
    }
}
```

### UpdateStateNotifier

```kotlin
class UpdateStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notify progress change
    }
}
```

## UI integration

```kotlin
@Composable
fun UpdateStateScreen(
    viewModel: UpdateStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppUpdateState.Render(config)
}
```

## Error handling

```kotlin
sealed class UpdateStateException(message: String) : Exception(message) {
    class DownloadFailed(message: String) : UpdateStateException(message)
    class InvalidProgress(message: String) : UpdateStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Downloads:** size Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient downloads** - downloads optimized
3. **efficient notification** - notification optimized

## Security

1. **progress validation** - progress between 0 and 1
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppUpdateState`
2. Implement `UpdateStateRenderer`
3. Implement `UpdateState`
4. Implement `UpdateDownloader`
5. Implement `UpdateStateNotifier`
6. Tests unitarios
