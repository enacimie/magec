# Design: MiniAppRestoreFromArchiveState

## Overview

The MiniAppRestoreFromArchiveState manages the restoration states from file for mini-apps. It provides restoration dialogs with options and actions.

## Responsibilities
1. **Render** restoration states defined in YAML
2. **Show** restoration confirmation
3. **Manage** restoration action
4. **Notify** restoration changes

## Architecture

```
MiniAppRestoreFromArchiveState
├── RestoreFromArchiveStateRenderer (state renderer)
├── RestoreFromArchiveState (restoration state)
├── RestoreFromArchiveActionManager (manager actions)
└── RestoreFromArchiveStateNotifier (state notifier)
```

## Flow restoration state

```
1. MiniAppRestoreFromArchiveState.render(config)
   └── RestoreFromArchiveStateRenderer.render(config)
       └── Show confirmation
       └── Show action
       └── Return RestoreFromArchiveStateView
   
2. MiniAppRestoreFromArchiveState.restore(id)
   └── RestoreFromArchiveActionManager.restore(id)
       └── Restore content
       └── Return Boolean
```

## Components

### MiniAppRestoreFromArchiveState

```kotlin
class MiniAppRestoreFromArchiveState(
    private val renderer: RestoreFromArchiveStateRenderer,
    private val state: RestoreFromArchiveState,
    private val actionManager: RestoreFromArchiveActionManager,
    private val notifier: RestoreFromArchiveStateNotifier
) {
    /**
     * Renders a restoration state.
     */
    @Composable
    fun Render(config: RestoreFromArchiveStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Restores content.
     */
    suspend fun restore(id: String): Boolean {
        return actionManager.restore(id)
    }
    
    /**
     * Returns the content to restore.
     */
    fun getRestoreContent(): String? {
        return state.getRestoreContent()
    }
    
    /**
     * Sets the content to restore.
     */
    fun setRestoreContent(id: String) {
        state.setRestoreContent(id)
        notifier.notifyChanged(id)
    }
}

data class RestoreFromArchiveStateConfig(
    val showWarning: Boolean = true
)
```

### RestoreFromArchiveStateRenderer

```kotlin
class RestoreFromArchiveStateRenderer {
    
    @Composable
    fun Render(config: RestoreFromArchiveStateConfig?) {
        val showWarning = config?.showWarning ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = Icons.Default.Unarchive,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Restore",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Warning
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Are you sure you want to restore this item? It will be available again.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // Actions
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { /* Cancel */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                
                Button(
                    onClick = { /* Restore */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Restore")
                }
            }
        }
    }
}
```

### RestoreFromArchiveState

```kotlin
class RestoreFromArchiveState {
    private var restoreContent: String? = null
    
    fun setRestoreContent(id: String) {
        restoreContent = id
    }
    
    fun getRestoreContent(): String? {
        return restoreContent
    }
}
```

### RestoreFromArchiveActionManager

```kotlin
class RestoreFromArchiveActionManager(
    private val httpClient: HttpClient
) {
    suspend fun restore(id: String): Boolean {
        // Restore content
        return true
    }
}
```

### RestoreFromArchiveStateNotifier

```kotlin
class RestoreFromArchiveStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun RestoreFromArchiveStateScreen(
    viewModel: RestoreFromArchiveStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppRestoreFromArchiveState.Render(config)
}
```

## Error handling

```kotlin
sealed class RestoreFromArchiveStateException(message: String) : Exception(message) {
    class RestoreFailed(message: String) : RestoreFromArchiveStateException(message)
    class InvalidId(message: String) : RestoreFromArchiveStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Restoration:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient restoration** - restoration optimized
3. **efficient notification** - notification optimized

## Security
1. **ID validation** - ID valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppRestoreFromArchiveState`
2. Implement `RestoreFromArchiveStateRenderer`
3. Implement `RestoreFromArchiveState`
4. Implement `RestoreFromArchiveActionManager`
5. Implement `RestoreFromArchiveStateNotifier`
6. Tests unitarios
