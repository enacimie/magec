# Design: MiniAppSortBar

## Overview

The MiniAppSortBar manages the sort bars for mini-apps. It provides sorting with direction and fields.

## Responsibilities

1. **Render** sort bars defined in YAML
2. **Manage** selection sort
3. **Show** fields sort
4. **Notify** changes sort

## Architecture

```
MiniAppSortBar
├── SortBarRenderer (bar renderer)
├── SortBarState (bar state)
├── SortSelectionManager (selection manager)
└── SortBarNotifier (bar notifier)
```

## bar Flow sort

```
1. MiniAppSortBar.render(fields, config)
   └── SortBarRenderer.render(fields, config)
       └── Show bar
       └── Configure selection
       └── Return SortBarView
   
2. MiniAppSortBar.select(field, order)
   └── SortSelectionManager.select(field, order)
       └── Set selection
       └── Notify change
```

## Components

### MiniAppSortBar

```kotlin
class MiniAppSortBar(
    private val renderer: SortBarRenderer,
    private val state: SortBarState,
    private val selectionManager: SortSelectionManager,
    private val notifier: SortBarNotifier
) {
    /**
     * Renders a bar sort.
     */
    @Composable
    fun Render(fields: List<SortField>, config: SortBarConfig? = null) {
        renderer.Render(fields, config)
    }
    
    /**
     * Selects a field sort.
     */
    fun select(field: String, order: SortOrder) {
        selectionManager.select(field, order)
        notifier.notifyChanged(field, order)
    }
    
    /**
     * Returns the selection current.
     */
    fun getSelection(): SortSelection? {
        return state.getSelection()
    }
    
    /**
     * Clears sorting.
     */
    fun clear() {
        state.clear()
        notifier.notifyCleared()
    }
}

data class SortField(
    val field: String,
    val label: String
)

data class SortBarConfig(
    val defaultField: String? = null,
    val defaultOrder: SortOrder = SortOrder.ASCENDING
)

data class SortSelection(
    val field: String,
    val order: SortOrder
)

enum class SortOrder {
    ASCENDING,
    DESCENDING
}
```

### SortBarRenderer

```kotlin
class SortBarRenderer {
    
    @Composable
    fun Render(fields: List<SortField>, config: SortBarConfig?) {
        var selectedField by remember { mutableStateOf(config?.defaultField ?: fields.firstOrNull()?.field ?: "") }
        var sortOrder by remember { mutableStateOf(config?.defaultOrder ?: SortOrder.ASCENDING) }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sort by:",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Multi-select field picker
            ExposedDropdownMenuBox(
                expanded = false,
                onExpandedChange = { }
            ) {
                OutlinedTextField(
                    value = selectedField,
                    onValueChange = { },
                    readOnly = true,
                    modifier = Modifier.menuAnchor()
                )
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // direction Button
            IconButton(
                onClick = {
                    sortOrder = if (sortOrder == SortOrder.ASCENDING) SortOrder.DESCENDING else SortOrder.ASCENDING
                }
            ) {
                Icon(
                    imageVector = if (sortOrder == SortOrder.ASCENDING) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = sortOrder.name
                )
            }
        }
    }
}
```

### SortBarState

```kotlin
class SortBarState {
    private var selection: SortSelection? = null
    
    fun select(field: String, order: SortOrder) {
        selection = SortSelection(field, order)
    }
    
    fun getSelection(): SortSelection? {
        return selection
    }
    
    fun clear() {
        selection = null
    }
}
```

### SortSelectionManager

```kotlin
class SortSelectionManager(
    private val state: SortBarState
) {
    fun select(field: String, order: SortOrder) {
        state.select(field, order)
    }
}
```

### SortBarNotifier

```kotlin
class SortBarNotifier {
    
    fun notifyChanged(field: String, order: SortOrder) {
        // Notify change sort
    }
    
    fun notifyCleared() {
        // Notify cleanup sort
    }
}
```

## UI integration

```kotlin
@Composable
fun SortBarScreen(
    viewModel: SortBarViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppSortBar.Render(fields, config)
}
```

## Error handling

```kotlin
sealed class SortBarException(message: String) : Exception(message) {
    class InvalidField(message: String) : SortBarException(message)
    class InvalidOrder(message: String) : SortBarException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Selection:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **field validation** - field valid
2. **order validation** - order valid
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppSortBar`
2. Implement `SortBarRenderer`
3. Implement `SortBarState`
4. Implement `SortSelectionManager`
5. Implement `SortBarNotifier`
6. Tests unitarios
