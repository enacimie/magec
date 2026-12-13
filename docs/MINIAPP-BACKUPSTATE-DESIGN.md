# Design: MiniAppBackupState

## Overview

The MiniAppBackupState manages the states backup for mini-apps. It provides indicators backup with progress and actions.

## Responsibilities

1. **Render** states backup defined in YAML
2. **Show** progress backup
3. **Manage** creation backup
4. **Notify** changes backup

## Architecture

```
MiniAppBackupState
├── BackupStateRenderer (state renderer)
├── BackupState (state backup)
├── BackupManager (manager backup)
└── BackupStateNotifier (state notifier)
```

## Flow state backup

```
1. MiniAppBackupState.render(config)
   └── BackupStateRenderer.render(config)
       └── Show indicator backup
       └── Show progress
       └── Show action
       └── Return BackupStateView
   
2. MiniAppBackupState.backup()
   └── BackupManager.backup()
       └── Create backup
       └── Return Boolean
```

## Components

### MiniAppBackupState

```kotlin
class MiniAppBackupState(
    private val renderer: BackupStateRenderer,
    private val state: BackupState,
    private val manager: BackupManager,
    private val notifier: BackupStateNotifier
) {
    /**
     * Renders a state backup.
     */
    @Composable
    fun Render(config: BackupStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Creates a backup.
     */
    suspend fun backup(): Boolean {
        return manager.backup()
    }
    
    /**
     * Returns the progress backup.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Sets the progress backup.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Checks if the backup is complete.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class BackupStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
)
```

### BackupStateRenderer

```kotlin
class BackupStateRenderer {
    
    @Composable
    fun Render(config: BackupStateConfig?) {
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
                imageVector = Icons.Default.Backup,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Creando backup...",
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

### BackupState

```kotlin
class BackupState {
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

### BackupManager

```kotlin
class BackupManager(
    private val context: Context
) {
    suspend fun backup(): Boolean {
        // Create backup
        return true
    }
}
```

### BackupStateNotifier

```kotlin
class BackupStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notify progress change
    }
}
```

## UI integration

```kotlin
@Composable
fun BackupStateScreen(
    viewModel: BackupStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppBackupState.Render(config)
}
```

## Error handling

```kotlin
sealed class BackupStateException(message: String) : Exception(message) {
    class BackupFailed(message: String) : BackupStateException(message)
    class InvalidProgress(message: String) : BackupStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Backup:** size Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient backup** - backup optimized
3. **efficient notification** - notification optimized

## Security

1. **progress validation** - progress between 0 and 1
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppBackupState`
2. Implement `BackupStateRenderer`
3. Implement `BackupState`
4. Implement `BackupManager`
5. Implement `BackupStateNotifier`
6. Tests unitarios
