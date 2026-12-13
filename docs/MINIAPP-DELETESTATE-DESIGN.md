# Design: MiniAppDeleteState

## Overview

The MiniAppDeleteState manages the deletion states for mini-apps. It provides confirmation dialogs with options and actions.

## Responsibilities
1. **Render** deletion states defined in YAML
2. **Show** deletion confirmation
3. **Manage** deletion action
4. **Notify** deletion changes

## Architecture

```
MiniAppDeleteState
├── DeleteStateRenderer (state renderer)
├── DeleteState (deletion state)
├── DeleteActionManager (manager actions)
└── DeleteStateNotifier (state notifier)
```

## Flow deletion state

```
1. MiniAppDeleteState.render(config)
   └── DeleteStateRenderer.render(config)
       └── Show confirmation
       └── Show action
       └── Return DeleteStateView
   
2. MiniAppDeleteState.delete(id)
   └── DeleteActionManager.delete(id)
       └── Delete content
       └── Return Boolean
```

## Components

### MiniAppDeleteState

```kotlin
class MiniAppDeleteState(
    private val renderer: DeleteStateRenderer,
    private val state: DeleteState,
    private val actionManager: DeleteActionManager,
    private val notifier: DeleteStateNotifier
) {
    /**
     * Renders a deletion state.
     */
    @Composable
    fun Render(config: DeleteStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Deletes content.
     */
    suspend fun delete(id: String): Boolean {
        return actionManager.delete(id)
    }
    
    /**
     * Returns the content to delete.
     */
    fun getDeleteContent(): String? {
        return state.getDeleteContent()
    }
    
    /**
     * Sets the content to delete.
     */
    fun setDeleteContent(id: String) {
        state.setDeleteContent(id)
        notifier.notifyChanged(id)
    }
}

data class DeleteStateConfig(
    val showWarning: Boolean = true
)
```

### DeleteStateRenderer

```kotlin
class DeleteStateRenderer {
    
    @Composable
    fun Render(config: DeleteStateConfig?) {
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
                imageVector = Icons.Default.Delete,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Delete",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Warning
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Are you sure you want to delete this item? This action cannot be undone.",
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
                    onClick = { /* Delete */ },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Delete")
                }
            }
        }
    }
}
```

### DeleteState

```kotlin
class DeleteState {
    private var deleteContent: String? = null
    
    fun setDeleteContent(id: String) {
        deleteContent = id
    }
    
    fun getDeleteContent(): String? {
        return deleteContent
    }
}
```

### DeleteActionManager

```kotlin
class DeleteActionManager(
    private val httpClient: HttpClient
) {
    suspend fun delete(id: String): Boolean {
        // Delete content
        return true
    }
}
```

### DeleteStateNotifier

```kotlin
class DeleteStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun DeleteStateScreen(
    viewModel: DeleteStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppDeleteState.Render(config)
}
```

## Error handling

```kotlin
sealed class DeleteStateException(message: String) : Exception(message) {
    class DeleteFailed(message: String) : DeleteStateException(message)
    class InvalidId(message: String) : DeleteStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Deletion:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient deletion** - deletion optimized
3. **efficient notification** - notification optimized

## Security
1. **ID validation** - ID valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppDeleteState`
2. Implement `DeleteStateRenderer`
3. Implement `DeleteState`
4. Implement `DeleteActionManager`
5. Implement `DeleteStateNotifier`
6. Tests unitarios
