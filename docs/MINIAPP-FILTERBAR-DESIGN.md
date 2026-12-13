# Design: MiniAppFilterBar

## Overview

The MiniAppFilterBar manages the filters bars for mini-apps. It provides filters with chips, selection and cleanup.

## Responsibilities

1. **Render** filters bars defined in YAML
2. **Manage** filters selection
3. **Show** filter chips
4. **Notify** filter changes

## Architecture

```
MiniAppFilterBar
├── FilterBarRenderer (bar renderer)
├── FilterBarState (bar state)
├── FilterSelectionManager (selection manager)
└── FilterBarNotifier (bar notifier)
```

## bar filters Flow

```
1. MiniAppFilterBar.render(filters, config)
   └── FilterBarRenderer.render(filters, config)
       └── Show bar
       └── Configure selection
       └── Return FilterBarView
   
2. MiniAppFilterBar.select(filter, value)
   └── FilterSelectionManager.select(filter, value)
       └── Set selection
       └── Notify change
```

## Components

### MiniAppFilterBar

```kotlin
class MiniAppFilterBar(
    private val renderer: FilterBarRenderer,
    private val state: FilterBarState,
    private val selectionManager: FilterSelectionManager,
    private val notifier: FilterBarNotifier
) {
    /**
     * Renders a filter bar.
     */
    @Composable
    fun Render(filters: List<FilterItem>, config: FilterBarConfig? = null) {
        renderer.Render(filters, config)
    }
    
    /**
     * Selects a filter.
     */
    fun select(filter: String, value: String) {
        selectionManager.select(filter, value)
        notifier.notifyChanged(filter, value)
    }
    
    /**
     * Returns a filter selection.
     */
    fun getSelection(filter: String): String? {
        return state.getSelection(filter)
    }
    
    /**
     * Clears all the filters.
     */
    fun clear() {
        state.clear()
        notifier.notifyCleared()
    }
    
    /**
     * Checks if there is filters activos.
     */
    fun hasActiveFilters(): Boolean {
        return state.hasActiveFilters()
    }
}

data class FilterItem(
    val field: String,
    val label: String,
    val options: List<String>
)

data class FilterBarConfig(
    val showClearButton: Boolean = true,
    val scrollable: Boolean = true
)
```

### FilterBarRenderer

```kotlin
class FilterBarRenderer {
    
    @Composable
    fun Render(filters: List<FilterItem>, config: FilterBarConfig?) {
        val showClearButton = config?.showClearButton ?: true
        val scrollable = config?.scrollable ?: true
        
        Column {
            // filters Bar
            if (scrollable) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filters) { filter ->
                        FilterChip(
                            selected = false,
                            onClick = { /* Select */ },
                            label = { Text(filter.label) }
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filters.forEach { filter ->
                        FilterChip(
                            selected = false,
                            onClick = { /* Select */ },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }
            
            // clear Button
            if (showClearButton) {
                TextButton(
                    onClick = { /* Clear filters */ }
                ) {
                    Text("Clear filters")
                }
            }
        }
    }
}
```

### FilterBarState

```kotlin
class FilterBarState {
    private val selections = mutableMapOf<String, String>()
    
    fun select(filter: String, value: String) {
        selections[filter] = value
    }
    
    fun getSelection(filter: String): String? {
        return selections[filter]
    }
    
    fun clear() {
        selections.clear()
    }
    
    fun hasActiveFilters(): Boolean {
        return selections.isNotEmpty()
    }
}
```

### FilterSelectionManager

```kotlin
class FilterSelectionManager(
    private val state: FilterBarState
) {
    fun select(filter: String, value: String) {
        state.select(filter, value)
    }
    
    fun deselect(filter: String) {
        // Deseleccionar filter
    }
}
```

### FilterBarNotifier

```kotlin
class FilterBarNotifier {
    
    fun notifyChanged(filter: String, value: String) {
        // Notify filter change
    }
    
    fun notifyCleared() {
        // Notify filters cleanup
    }
}
```

## UI integration

```kotlin
@Composable
fun FilterBarScreen(
    viewModel: FilterBarViewModel = koinViewModel()
) {
    val filters by viewModel.filters.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppFilterBar.Render(filters, config)
}
```

## Error handling

```kotlin
sealed class FilterBarException(message: String) : Exception(message) {
    class InvalidFilter(message: String) : FilterBarException(message)
    class InvalidSelection(message: String) : FilterBarException(message)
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

1. **filter validation** - filter valid
2. **selection validation** - selection valid
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppFilterBar`
2. Implement `FilterBarRenderer`
3. Implement `FilterBarState`
4. Implement `FilterSelectionManager`
5. Implement `FilterBarNotifier`
6. Tests unitarios
