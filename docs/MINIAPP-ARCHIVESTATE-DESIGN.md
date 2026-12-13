# Design: MiniAppArchiveState

## Overview

The MiniAppArchiveState manages the file states for mini-apps. It provides file dialogs with options and actions.

## Responsibilities
1. **Render** file states defined in YAML
2. **Show** file confirmation
3. **Manage** file action
4. **Notify** file changes

## Architecture

```
MiniAppArchiveState
├── ArchiveStateRenderer (state renderer)
├── ArchiveState (file state)
├── ArchiveActionManager (manager actions)
└── ArchiveStateNotifier (state notifier)
```

## Flow file state

```
1. MiniAppArchiveState.render(config)
   └── ArchiveStateRenderer.render(config)
       └── Show confirmation
       └── Show action
       └── Return ArchiveStateView
   
2. MiniAppArchiveState.archive(id)
   └── ArchiveActionManager.archive(id)
       └── Archive content
       └── Return Boolean
```

## Components

### MiniAppArchiveState

```kotlin
class MiniAppArchiveState(
    private val renderer: ArchiveStateRenderer,
    private val state: ArchiveState,
    private val actionManager: ArchiveActionManager,
    private val notifier: ArchiveStateNotifier
) {
    /**
     * Renders a file state.
     */
    @Composable
    fun Render(config: ArchiveStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Archives content.
     */
    suspend fun archive(id: String): Boolean {
        return actionManager.archive(id)
    }
    
    /**
     * Returns the content to archive.
     */
    fun getArchiveContent(): String? {
        return state.getArchiveContent()
    }
    
    /**
     * Sets the content to archive.
     */
    fun setArchiveContent(id: String) {
        state.setArchiveContent(id)
        notifier.notifyChanged(id)
    }
}

data class ArchiveStateConfig(
    val showWarning: Boolean = true
)
```

### ArchiveStateRenderer

```kotlin
class ArchiveStateRenderer {
    
    @Composable
    fun Render(config: ArchiveStateConfig?) {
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
                imageVector = Icons.Default.Archive,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Archive",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Warning
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Are you sure you want to archive this item? It will not be available until you restore it.",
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
                    onClick = { /* Archive */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Archive")
                }
            }
        }
    }
}
```

### ArchiveState

```kotlin
class ArchiveState {
    private var archiveContent: String? = null
    
    fun setArchiveContent(id: String) {
        archiveContent = id
    }
    
    fun getArchiveContent(): String? {
        return archiveContent
    }
}
```

### ArchiveActionManager

```kotlin
class ArchiveActionManager(
    private val httpClient: HttpClient
) {
    suspend fun archive(id: String): Boolean {
        // Archive content
        return true
    }
}
```

### ArchiveStateNotifier

```kotlin
class ArchiveStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun ArchiveStateScreen(
    viewModel: ArchiveStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppArchiveState.Render(config)
}
```

## Error handling

```kotlin
sealed class ArchiveStateException(message: String) : Exception(message) {
    class ArchiveFailed(message: String) : ArchiveStateException(message)
    class InvalidId(message: String) : ArchiveStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Archive:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient archive** - archive optimized
3. **efficient notification** - notification optimized

## Security
1. **ID validation** - ID valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppArchiveState`
2. Implement `ArchiveStateRenderer`
3. Implement `ArchiveState`
4. Implement `ArchiveActionManager`
5. Implement `ArchiveStateNotifier`
6. Tests unitarios
