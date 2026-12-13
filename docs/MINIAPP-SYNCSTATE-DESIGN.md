# Design: MiniAppSyncState

## Overview

The MiniAppSyncState manages the sync states for mini-apps. It provides sync indicators with progress and actions.

## Responsibilities

1. **Render** sync states defined in YAML
2. **Show** sync progress
3. **Manage** sync data
4. **Notify** sync changes

## Architecture

```
MiniAppSyncState
├── SyncStateRenderer (state renderer)
├── SyncState (sync state)
├── SyncManager (sync manager)
└── SyncStateNotifier (state notifier)
```

## Flow sync state

```
1. MiniAppSyncState.render(config)
   └── SyncStateRenderer.render(config)
       └── Show sync indicator
       └── Show progress
       └── Show action
       └── Return SyncStateView
   
2. MiniAppSyncState.sync()
   └── SyncManager.sync()
       └── Sync data
       └── Return Boolean
```

## Components

### MiniAppSyncState

```kotlin
class MiniAppSyncState(
    private val renderer: SyncStateRenderer,
    private val state: SyncState,
    private val manager: SyncManager,
    private val notifier: SyncStateNotifier
) {
    /**
     * Renders a sync state.
     */
    @Composable
    fun Render(config: SyncStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Syncs the data.
     */
    suspend fun sync(): Boolean {
        return manager.sync()
    }
    
    /**
     * Returns the sync progress.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Sets the sync progress.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Checks if sync is complete.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class SyncStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
)
```

### SyncStateRenderer

```kotlin
class SyncStateRenderer {
    
    @Composable
    fun Render(config: SyncStateConfig?) {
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
                imageVector = Icons.Default.Sync,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Sincronizando...",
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

### SyncState

```kotlin
class SyncState {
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

### SyncManager

```kotlin
class SyncManager(
    private val httpClient: HttpClient
) {
    suspend fun sync(): Boolean {
        // Sync data
        return true
    }
}
```

### SyncStateNotifier

```kotlin
class SyncStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notify progress change
    }
}
```

## UI integration

```kotlin
@Composable
fun SyncStateScreen(
    viewModel: SyncStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppSyncState.Render(config)
}
```

## Error handling

```kotlin
sealed class SyncStateException(message: String) : Exception(message) {
    class SyncFailed(message: String) : SyncStateException(message)
    class InvalidProgress(message: String) : SyncStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Sync:** depends on the data
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient sync** - sync optimized
3. **efficient notification** - notification optimized

## Security

1. **progress validation** - progress between 0 and 1
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppSyncState`
2. Implement `SyncStateRenderer`
3. Implement `SyncState`
4. Implement `SyncManager`
5. Implement `SyncStateNotifier`
6. Tests unitarios
