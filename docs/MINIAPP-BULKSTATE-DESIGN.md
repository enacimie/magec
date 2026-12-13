# Design: MiniAppBulkState

## Overview

The MiniAppBulkState manages the bulk operation states for mini-apps. It provides multiselect and bulk operations.

## Responsibilities
1. **Render** bulk operation states defined in YAML
2. **Show** operations bulk options
3. **Manage** multiselect
4. **Notify** selection changes

## Architecture

```
MiniAppBulkState
├── BulkStateRenderer (state renderer)
├── BulkState (selection state)
├── BulkActionManager (manager actions)
└── BulkStateNotifier (state notifier)
```

## Flow operation state in bulk

```
1. MiniAppBulkState.render(config)
   └── BulkStateRenderer.render(config)
       └── Show multiselect
       └── Show bulk actions
       └── Return BulkStateView
   
2. MiniAppBulkState.execute(action)
   └── BulkActionManager.execute(action)
       └── Run operation bulk
       └── Return Boolean
```

## Components

### MiniAppBulkState

```kotlin
class MiniAppBulkState(
    private val renderer: BulkStateRenderer,
    private val state: BulkState,
    private val actionManager: BulkActionManager,
    private val notifier: BulkStateNotifier
) {
    /**
     * Renders an operation state in bulk.
     */
    @Composable
    fun Render(config: BulkStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Runs an operation bulk.
     */
    suspend fun execute(action: BulkAction): Boolean {
        return actionManager.execute(action)
    }
    
    /**
     * Selects an item.
     */
    fun select(id: String) {
        state.select(id)
        notifier.notifyChanged(state.getSelected())
    }
    
    /**
     * Deselecciona an item.
     */
    fun deselect(id: String) {
        state.deselect(id)
        notifier.notifyChanged(state.getSelected())
    }
    
    /**
     * Selects all the items.
     */
    fun selectAll(ids: List<String>) {
        state.selectAll(ids)
        notifier.notifyChanged(state.getSelected())
    }
    
    /**
     * Clears the selection.
     */
    fun clearSelection() {
        state.clear()
        notifier.notifyChanged(emptySet())
    }
    
    /**
     * Returns the items selected.
     */
    fun getSelected(): Set<String> {
        return state.getSelected()
    }
    
    /**
     * Checks if there is items selected.
     */
    fun hasSelection(): Boolean {
        return state.getSelected().isNotEmpty()
    }
}

data class BulkStateConfig(
    val showSelectAll: Boolean = true,
    val actions: List<BulkAction> = emptyList()
)

data class BulkAction(
    val type: BulkActionType,
    val label: String
)

enum class BulkActionType {
    DELETE,
    ARCHIVE,
    EXPORT,
    SHARE
}
```

### BulkStateRenderer

```kotlin
class BulkStateRenderer {
    
    @Composable
    fun Render(config: BulkStateConfig?) {
        val showSelectAll = config?.showSelectAll ?: true
        val actions = config?.actions ?: emptyList()
        
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Bar actions
            if (actions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSelectAll) {
                        TextButton(
                            onClick = { /* Select whole */ }
                        ) {
                            Text("Select all")
                        }
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    
                    actions.forEach { action ->
                        TextButton(
                            onClick = { /* Run action */ }
                        ) {
                            Text(action.label)
                        }
                    }
                }
            }
            
            // items List with selection
            // ...
        }
    }
}
```

### BulkState

```kotlin
class BulkState {
    private val selected = mutableSetOf<String>()
    
    fun select(id: String) {
        selected.add(id)
    }
    
    fun deselect(id: String) {
        selected.remove(id)
    }
    
    fun selectAll(ids: List<String>) {
        selected.addAll(ids)
    }
    
    fun getSelected(): Set<String> {
        return selected.toSet()
    }
    
    fun clear() {
        selected.clear()
    }
    
    fun isSelected(id: String): Boolean {
        return selected.contains(id)
    }
}
```

### BulkActionManager

```kotlin
class BulkActionManager(
    private val httpClient: HttpClient
) {
    suspend fun execute(action: BulkAction): Boolean {
        // Run operation bulk
        return true
    }
}
```

### BulkStateNotifier

```kotlin
class BulkStateNotifier {
    
    fun notifyChanged(selected: Set<String>) {
        // Notify selection change
    }
}
```

## UI integration

```kotlin
@Composable
fun BulkStateScreen(
    viewModel: BulkStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val selected by viewModel.selected.collectAsState()
    
    MiniAppBulkState.Render(config)
}
```

## Error handling

```kotlin
sealed class BulkStateException(message: String) : Exception(message) {
    class ActionFailed(message: String) : BulkStateException(message)
    class InvalidSelection(message: String) : BulkStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Operation:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient operation** - operation optimized
3. **efficient notification** - notification optimized

## Security
1. **selection validation** - selection valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppBulkState`
2. Implement `BulkStateRenderer`
3. Implement `BulkState`
4. Implement `BulkActionManager`
5. Implement `BulkStateNotifier`
6. Tests unitarios
