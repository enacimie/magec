# Design: MiniAppSort

## Overview

The MiniAppSort manages sorting for mini-apps. It provides sorting ascending and descending for any field.

## Responsibilities

1. **Sort** lists of mini-apps
2. **Manage** state sort
3. **Validate** fields sort
4. **Notify** changes sort

## Architecture

```
MiniAppSort
├── SortEngine (motor sort)
├── SortState (state sort)
├── SortValidator (validator sort)
└── SortNotifier (notifier sort)
```

## Sort flow

```
1. MiniAppSort.sort(field, order)
   └── SortEngine.sort(field, order)
       └── Validate field
       └── Sort list
       └── Return list ordenada
   
2. MiniAppSort.clear()
   └── SortState.clear()
       └── Clear sorting
       └── Return list without sort
```

## Components

### MiniAppSort

```kotlin
class MiniAppSort(
    private val engine: SortEngine,
    private val state: SortState,
    private val validator: SortValidator,
    private val notifier: SortNotifier
) {
    /**
     * Sorts a list.
     */
    fun sort(field: String, order: SortOrder): List<Any> {
        return engine.sort(field, order)
    }
    
    /**
     * Clears sorting.
     */
    fun clear() {
        state.clear()
        notifier.notifyCleared()
    }
    
    /**
     * Returns the field sort current.
     */
    fun getSortField(): String? {
        return state.getField()
    }
    
    /**
     * Returns the order current.
     */
    fun getSortOrder(): SortOrder {
        return state.getOrder()
    }
    
    /**
     * Validates a field sort.
     */
    fun validate(field: String): Boolean {
        return validator.validate(field)
    }
}
```

### SortEngine

```kotlin
class SortEngine {
    
    fun sort(field: String, order: SortOrder): List<Any> {
        // Sort list per field and order
        return emptyList()
    }
}
```

### SortState

```kotlin
class SortState {
    private var field: String? = null
    private var order: SortOrder = SortOrder.ASCENDING
    
    fun set(field: String, order: SortOrder) {
        this.field = field
        this.order = order
    }
    
    fun getField(): String? {
        return field
    }
    
    fun getOrder(): SortOrder {
        return order
    }
    
    fun clear() {
        field = null
        order = SortOrder.ASCENDING
    }
}

enum class SortOrder {
    ASCENDING,
    DESCENDING
}
```

### SortValidator

```kotlin
class SortValidator {
    
    fun validate(field: String): Boolean {
        // Validate field sort
        return true
    }
}
```

### SortNotifier

```kotlin
class SortNotifier {
    
    fun notifySorted(field: String, order: SortOrder) {
        // Notify sorting
    }
    
    fun notifyCleared() {
        // Notify cleanup
    }
}
```

## UI integration

```kotlin
@Composable
fun SortScreen(
    viewModel: SortViewModel = koinViewModel()
) {
    val sortField by viewModel.sortField.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    
    Column {
        // Multi-select field picker
        DropdownMenu(
            options = listOf("name", "date", "size"),
            selected = sortField,
            onSelected = { viewModel.sort(it, sortOrder) }
        )
        
        // Multi-select order picker
        Row {
            Button(
                onClick = { viewModel.sort(sortField ?: "name", SortOrder.ASCENDING) }
            ) {
                Text("Ascending")
            }
            
            Button(
                onClick = { viewModel.sort(sortField ?: "name", SortOrder.DESCENDING) }
            ) {
                Text("Descending")
            }
        }
        
        Button(
            onClick = { viewModel.clear() }
        ) {
            Text("Clear sort")
        }
    }
}
```

## Error handling

```kotlin
sealed class SortException(message: String) : Exception(message) {
    class InvalidField(message: String) : SortException(message)
    class SortFailed(message: String) : SortException(message)
    class ValidationFailed(message: String) : SortException(message)
}
```

## Performance

### Objetivos

- **Sorting:** < 10ms
- **Validation:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **incremental sorting** - sort only changes
3. **efficient validation** - validation optimized

## Security

1. **field validation** - field valid
2. **size limit** - field < 100 characters
3. **HTML escape** - avoid XSS

## Next steps

1. Implement `MiniAppSort`
2. Implement `SortEngine`
3. Implement `SortState`
4. Implement `SortValidator`
5. Implement `SortNotifier`
6. Tests unitarios
