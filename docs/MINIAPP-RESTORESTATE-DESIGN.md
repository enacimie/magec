# Design: MiniAppRestoreState

## Overview

The MiniAppRestoreState manages the restoration states for mini-apps. It provides restoration indicators with progress and actions.

## Responsibilities

1. **Render** restoration states defined in YAML
2. **Show** restoration progress
3. **Manage** restoration data
4. **Notify** restoration changes

## Architecture

```
MiniAppRestoreState
├── RestoreStateRenderer (state renderer)
├── RestoreState (restoration state)
├── RestoreManager (restoration manager)
└── RestoreStateNotifier (state notifier)
```

## Flow restoration state

```
1. MiniAppRestoreState.render(config)
   └── RestoreStateRenderer.render(config)
       └── Show restoration indicator
       └── Show progress
       └── Show action
       └── Return RestoreStateView
   
2. MiniAppRestoreState.restore()
   └── RestoreManager.restore()
       └── Restore data
       └── Return Boolean
```

## Components

### MiniAppRestoreState

```kotlin
class MiniAppRestoreState(
    private val renderer: RestoreStateRenderer,
    private val state: RestoreState,
    private val manager: RestoreManager,
    private val notifier: RestoreStateNotifier
) {
    /**
     * Renders a restoration state.
     */
    @Composable
    fun Render(config: RestoreStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Restores the data.
     */
    suspend fun restore(): Boolean {
        return manager.restore()
    }
    
    /**
     * Returns the restoration progress.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Sets the restoration progress.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Checks if the restoration is complete.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class RestoreStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
)
```

### RestoreStateRenderer

```kotlin
class RestoreStateRenderer {
    
    @Composable
    fun Render(config: RestoreStateConfig?) {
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
                imageVector = Icons.Default.Restore,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Restaurando...",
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

### RestoreState

```kotlin
class RestoreState {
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

### RestoreManager

```kotlin
class RestoreManager(
    private val context: Context
) {
    suspend fun restore(): Boolean {
        // Restore data
        return true
    }
}
```

### RestoreStateNotifier

```kotlin
class RestoreStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notify progress change
    }
}
```

## UI integration

```kotlin
@Composable
fun RestoreStateScreen(
    viewModel: RestoreStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppRestoreState.Render(config)
}
```

## Error handling

```kotlin
sealed class RestoreStateException(message: String) : Exception(message) {
    class RestoreFailed(message: String) : RestoreStateException(message)
    class InvalidProgress(message: String) : RestoreStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Restoration:** size Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient restoration** - restoration optimized
3. **efficient notification** - notification optimized

## Security

1. **progress validation** - progress between 0 and 1
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppRestoreState`
2. Implement `RestoreStateRenderer`
3. Implement `RestoreState`
4. Implement `RestoreManager`
5. Implement `RestoreStateNotifier`
6. Tests unitarios
