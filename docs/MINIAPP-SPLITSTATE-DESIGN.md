# Design: MiniAppSplitState

## Overview

The MiniAppSplitState manages the split states for mini-apps. It provides split dialogs with options and actions.

## Responsibilities
1. **Render** split states defined in YAML
2. **Show** split options
3. **Manage** split action
4. **Notify** split changes

## Architecture

```
MiniAppSplitState
├── SplitStateRenderer (state renderer)
├── SplitState (split state)
├── SplitActionManager (manager actions)
└── SplitStateNotifier (state notifier)
```

## Flow split state

```
1. MiniAppSplitState.render(config)
   └── SplitStateRenderer.render(config)
       └── Show split options
       └── Show action
       └── Return SplitStateView
   
2. MiniAppSplitState.split(data)
   └── SplitActionManager.split(data)
       └── Split content
       └── Return Boolean
```

## Components

### MiniAppSplitState

```kotlin
class MiniAppSplitState(
    private val renderer: SplitStateRenderer,
    private val state: SplitState,
    private val actionManager: SplitActionManager,
    private val notifier: SplitStateNotifier
) {
    /**
     * Renders a split state.
     */
    @Composable
    fun Render(config: SplitStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Splits content.
     */
    suspend fun split(data: SplitData): Boolean {
        return actionManager.split(data)
    }
    
    /**
     * Returns the content to split.
     */
    fun getSplitContent(): SplitData? {
        return state.getSplitContent()
    }
    
    /**
     * Sets the content to split.
     */
    fun setSplitContent(data: SplitData) {
        state.setSplitContent(data)
        notifier.notifyChanged(data)
    }
}

data class SplitStateConfig(
    val showPreview: Boolean = true
)

data class SplitData(
    val source: String,
    val parts: List<String>
)
```

### SplitStateRenderer

```kotlin
class SplitStateRenderer {
    
    @Composable
    fun Render(config: SplitStateConfig?) {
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
                imageVector = Icons.Default.CallSplit,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Split",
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
                            text = "Split preview",
                            style = MaterialTheme.typography.titleSmall
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "The content will be split into parts.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // split Action
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Split */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Split")
            }
        }
    }
}
```

### SplitState

```kotlin
class SplitState {
    private var splitContent: SplitData? = null
    
    fun setSplitContent(data: SplitData) {
        splitContent = data
    }
    
    fun getSplitContent(): SplitData? {
        return splitContent
    }
}
```

### SplitActionManager

```kotlin
class SplitActionManager(
    private val httpClient: HttpClient
) {
    suspend fun split(data: SplitData): Boolean {
        // Split content
        return true
    }
}
```

### SplitStateNotifier

```kotlin
class SplitStateNotifier {
    
    fun notifyChanged(data: SplitData) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun SplitStateScreen(
    viewModel: SplitStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppSplitState.Render(config)
}
```

## Error handling

```kotlin
sealed class SplitStateException(message: String) : Exception(message) {
    class SplitFailed(message: String) : SplitStateException(message)
    class InvalidData(message: String) : SplitStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Split:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient split** - split optimized
3. **efficient notification** - notification optimized

## Security
1. **Validation data** - data valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppSplitState`
2. Implement `SplitStateRenderer`
3. Implement `SplitState`
4. Implement `SplitActionManager`
5. Implement `SplitStateNotifier`
6. Tests unitarios
