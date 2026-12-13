# Design: MiniAppMergeState

## Overview

The MiniAppMergeState manages the merge states for mini-apps. It provides merge dialogs with options and actions.

## Responsibilities
1. **Render** merge states defined in YAML
2. **Show** merge options
3. **Manage** merge action
4. **Notify** merge changes

## Architecture

```
MiniAppMergeState
├── MergeStateRenderer (state renderer)
├── MergeState (merge state)
├── MergeActionManager (manager actions)
└── MergeStateNotifier (state notifier)
```

## Flow merge state

```
1. MiniAppMergeState.render(config)
   └── MergeStateRenderer.render(config)
       └── Show merge options
       └── Show action
       └── Return MergeStateView
   
2. MiniAppMergeState.merge(data)
   └── MergeActionManager.merge(data)
       └── Merge content
       └── Return Boolean
```

## Components

### MiniAppMergeState

```kotlin
class MiniAppMergeState(
    private val renderer: MergeStateRenderer,
    private val state: MergeState,
    private val actionManager: MergeActionManager,
    private val notifier: MergeStateNotifier
) {
    /**
     * Renders a merge state.
     */
    @Composable
    fun Render(config: MergeStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Merges content.
     */
    suspend fun merge(data: MergeData): Boolean {
        return actionManager.merge(data)
    }
    
    /**
     * Returns the content to merge.
     */
    fun getMergeContent(): MergeData? {
        return state.getMergeContent()
    }
    
    /**
     * Sets the content to merge.
     */
    fun setMergeContent(data: MergeData) {
        state.setMergeContent(data)
        notifier.notifyChanged(data)
    }
}

data class MergeStateConfig(
    val showPreview: Boolean = true
)

data class MergeData(
    val source: String,
    val target: String,
    val conflicts: List<String>
}
```

### MergeStateRenderer

```kotlin
class MergeStateRenderer {
    
    @Composable
    fun Render(config: MergeStateConfig?) {
        val showPreview = config?.showPreview ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = Icons.Default.MergeType,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Merge",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // preview
            if (showPreview) {
                Spacer(modifier = Modifier.height(16.dp))
                
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Merge preview",
                            style = MaterialTheme.typography.titleSmall
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "The selected changes will be merged.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // merge Action
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Merge */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Merge")
            }
        }
    }
}
```

### MergeState

```kotlin
class MergeState {
    private var mergeContent: MergeData? = null
    
    fun setMergeContent(data: MergeData) {
        mergeContent = data
    }
    
    fun getMergeContent(): MergeData? {
        return mergeContent
    }
}
```

### MergeActionManager

```kotlin
class MergeActionManager(
    private val httpClient: HttpClient
) {
    suspend fun merge(data: MergeData): Boolean {
        // Merge content
        return true
    }
}
```

### MergeStateNotifier

```kotlin
class MergeStateNotifier {
    
    fun notifyChanged(data: MergeData) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun MergeStateScreen(
    viewModel: MergeStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppMergeState.Render(config)
}
```

## Error handling

```kotlin
sealed class MergeStateException(message: String) : Exception(message) {
    class MergeFailed(message: String) : MergeStateException(message)
    class InvalidData(message: String) : MergeStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Merge:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient merge** - merge optimized
3. **efficient notification** - notification optimized

## Security
1. **Validation data** - data valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppMergeState`
2. Implement `MergeStateRenderer`
3. Implement `MergeState`
4. Implement `MergeActionManager`
5. Implement `MergeStateNotifier`
6. Tests unitarios
