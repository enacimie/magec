# Design: MiniAppConflictState

## Overview

The MiniAppConflictState manages the conflict states for mini-apps. It provides conflicts resolution with options and actions.

## Responsibilities

1. **Render** conflict states defined in YAML
2. **Show** resolution options
3. **Manage** conflicts resolution
4. **Notify** conflict changes

## Architecture

```
MiniAppConflictState
├── ConflictStateRenderer (state renderer)
├── ConflictState (conflict state)
├── ConflictResolver (conflicts resolutor)
└── ConflictStateNotifier (state notifier)
```

## Flow conflict state

```
1. MiniAppConflictState.render(conflict, config)
   └── ConflictStateRenderer.render(conflict, config)
       └── Show resolution options
       └── Show action
       └── Return ConflictStateView
   
2. MiniAppConflictState.resolve(strategy)
   └── ConflictResolver.resolve(strategy)
       └── Resolver conflict
       └── Return Boolean
```

## Components

### MiniAppConflictState

```kotlin
class MiniAppConflictState(
    private val renderer: ConflictStateRenderer,
    private val state: ConflictState,
    private val resolver: ConflictResolver,
    private val notifier: ConflictStateNotifier
) {
    /**
     * Renders a conflict state.
     */
    @Composable
    fun Render(conflict: ConflictData, config: ConflictStateConfig? = null) {
        renderer.Render(conflict, config)
    }
    
    /**
     * Resuelve the conflict.
     */
    suspend fun resolve(strategy: ConflictStrategy): Boolean {
        return resolver.resolve(strategy)
    }
    
    /**
     * Returns the conflict current.
     */
    fun getConflict(): ConflictData? {
        return state.getConflict()
    }
    
    /**
     * Checks if there is a conflict.
     */
    fun hasConflict(): Boolean {
        return state.hasConflict()
    }
}

data class ConflictData(
    val id: String,
    val localVersion: String,
    val remoteVersion: String,
    val field: String
)

data class ConflictStateConfig(
    val showMergeOption: Boolean = true
)

enum class ConflictStrategy {
    LOCAL_WINS,
    REMOTE_WINS,
    MERGE
}
```

### ConflictStateRenderer

```kotlin
class ConflictStateRenderer {
    
    @Composable
    fun Render(conflict: ConflictData, config: ConflictStateConfig?) {
        val showMergeOption = config?.showMergeOption ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Data conflict",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Message
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "A conflict was detected in field '${conflict.field}'.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // resolution Options
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = { /* Local wins */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use local version")
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Button(
                onClick = { /* Remote wins */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use remote version")
            }
            
            if (showMergeOption) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { /* Merge */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Merge versions")
                }
            }
        }
    }
}
```

### ConflictState

```kotlin
class ConflictState {
    private var conflict: ConflictData? = null
    
    fun setConflict(conflict: ConflictData) {
        this.conflict = conflict
    }
    
    fun getConflict(): ConflictData? {
        return conflict
    }
    
    fun hasConflict(): Boolean {
        return conflict != null
    }
    
    fun clear() {
        conflict = null
    }
}
```

### ConflictResolver

```kotlin
class ConflictResolver {
    suspend fun resolve(strategy: ConflictStrategy): Boolean {
        // Resolver conflict per strategy
        return true
    }
}
```

### ConflictStateNotifier

```kotlin
class ConflictStateNotifier {
    
    fun notifyChanged(conflict: ConflictData) {
        // Notify conflict change
    }
}
```

## UI integration

```kotlin
@Composable
fun ConflictStateScreen(
    viewModel: ConflictStateViewModel = koinViewModel()
) {
    val conflict by viewModel.conflict.collectAsState()
    val config by viewModel.config.collectAsState()
    
    conflict?.let {
        MiniAppConflictState.Render(it, config)
    }
}
```

## Error handling

```kotlin
sealed class ConflictStateException(message: String) : Exception(message) {
    class InvalidConflict(message: String) : ConflictStateException(message)
    class ResolutionFailed(message: String) : ConflictStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Resolution:** conflict Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient resolution** - resolution optimized
3. **efficient notification** - notification optimized

## Security

1. **conflict validation** - conflict valid
2. **strategy validation** - strategy valid
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppConflictState`
2. Implement `ConflictStateRenderer`
3. Implement `ConflictState`
4. Implement `ConflictResolver`
5. Implement `ConflictStateNotifier`
6. Tests unitarios
