# Design: MiniAppDuplicateState

## Overview

The MiniAppDuplicateState manages the duplication states for mini-apps. It provides duplication dialogs with options and actions.

## Responsibilities
1. **Render** duplication states defined in YAML
2. **Show** duplication confirmation
3. **Manage** duplication action
4. **Notify** duplication changes

## Architecture

```
MiniAppDuplicateState
├── DuplicateStateRenderer (state renderer)
├── DuplicateState (duplication state)
├── DuplicateActionManager (manager actions)
└── DuplicateStateNotifier (state notifier)
```

## Flow duplication state

```
1. MiniAppDuplicateState.render(config)
   └── DuplicateStateRenderer.render(config)
       └── Show confirmation
       └── Show action
       └── Return DuplicateStateView
   
2. MiniAppDuplicateState.duplicate(id)
   └── DuplicateActionManager.duplicate(id)
       └── Duplicate content
       └── Return Boolean
```

## Components

### MiniAppDuplicateState

```kotlin
class MiniAppDuplicateState(
    private val renderer: DuplicateStateRenderer,
    private val state: DuplicateState,
    private val actionManager: DuplicateActionManager,
    private val notifier: DuplicateStateNotifier
) {
    /**
     * Renders a duplication state.
     */
    @Composable
    fun Render(config: DuplicateStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Duplicates content.
     */
    suspend fun duplicate(id: String): Boolean {
        return actionManager.duplicate(id)
    }
    
    /**
     * Returns the content to duplicate.
     */
    fun getDuplicateContent(): String? {
        return state.getDuplicateContent()
    }
    
    /**
     * Sets the content to duplicate.
     */
    fun setDuplicateContent(id: String) {
        state.setDuplicateContent(id)
        notifier.notifyChanged(id)
    }
}

data class DuplicateStateConfig(
    val showWarning: Boolean = true
)
```

### DuplicateStateRenderer

```kotlin
class DuplicateStateRenderer {
    
    @Composable
    fun Render(config: DuplicateStateConfig?) {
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
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Duplicate",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Warning
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Are you sure you want to duplicate this item? An identical copy will be created.",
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
                    onClick = { /* Duplicate */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Duplicate")
                }
            }
        }
    }
}
```

### DuplicateState

```kotlin
class DuplicateState {
    private var duplicateContent: String? = null
    
    fun setDuplicateContent(id: String) {
        duplicateContent = id
    }
    
    fun getDuplicateContent(): String? {
        return duplicateContent
    }
}
```

### DuplicateActionManager

```kotlin
class DuplicateActionManager(
    private val httpClient: HttpClient
) {
    suspend fun duplicate(id: String): Boolean {
        // Duplicate content
        return true
    }
}
```

### DuplicateStateNotifier

```kotlin
class DuplicateStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun DuplicateStateScreen(
    viewModel: DuplicateStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppDuplicateState.Render(config)
}
```

## Error handling

```kotlin
sealed class DuplicateStateException(message: String) : Exception(message) {
    class DuplicateFailed(message: String) : DuplicateStateException(message)
    class InvalidId(message: String) : DuplicateStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Duplication:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient duplication** - duplication optimized
3. **efficient notification** - notification optimized

## Security
1. **ID validation** - ID valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppDuplicateState`
2. Implement `DuplicateStateRenderer`
3. Implement `DuplicateState`
4. Implement `DuplicateActionManager`
5. Implement `DuplicateStateNotifier`
6. Tests unitarios
