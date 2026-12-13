# Design: MiniAppFilter

## Overview

The MiniAppFilter manages the filters for mini-apps. It provides filters chips rendered, selection, dates range and toggles.

## Responsibilities

1. **Render** filters defined in YAML
2. **Manage** filter state
3. **Apply** filters to lists
4. **Validate** filters values

## Architecture

```
MiniAppFilter
├── FilterRenderer (filter renderer)
├── FilterState (filter state)
├── FilterApplier (filters aplicador)
└── FilterValidator (filter validator)
```

## filter Flow

```
1. MiniAppFilter.render(screen)
   └── FilterRenderer.render(screen)
       └── Get filters
       └── Render each filter
       └── Return FilterView
   
2. MiniAppFilter.apply(filter)
   └── FilterApplier.apply(filter)
       └── Apply filter to list
       └── Return list filtrada
   
3. MiniAppFilter.clear()
   └── FilterState.clear()
       └── Clear all the filters
       └── Return list without filter
```

## Components

### MiniAppFilter

```kotlin
class MiniAppFilter(
    private val renderer: FilterRenderer,
    private val state: FilterState,
    private val applier: FilterApplier,
    private val validator: FilterValidator
) {
    /**
     * Renders a screen filters.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Applies a filter.
     */
    fun apply(filter: FilterConfig, value: Any?) {
        state.setValue(filter.field, value)
        applier.apply(filter, value)
    }
    
    /**
     * Clears all the filters.
     */
    fun clear() {
        state.clear()
        applier.clear()
    }
    
    /**
     * Returns the filters values.
     */
    fun getFilterValues(): Map<String, Any?> {
        return state.getValues()
    }
    
    /**
     * Validates the filters values.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### FilterRenderer

```kotlin
class FilterRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        Column {
            screen.filter.forEach { filter ->
                when (filter.type) {
                    FilterType.CHIPS -> ChipsFilter(filter)
                    FilterType.SELECT -> SelectFilter(filter)
                    FilterType.DATE_RANGE -> DateRangeFilter(filter)
                    FilterType.TOGGLE -> ToggleFilter(filter)
                }
            }
        }
    }
    
    @Composable
    private fun ChipsFilter(filter: FilterConfig) {
        Column {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall
            )
            
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filter.values ?: emptyList()) { value ->
                    FilterChip(
                        selected = false,
                        onClick = { },
                        label = { Text(value) }
                    )
                }
            }
        }
    }
    
    @Composable
    private fun SelectFilter(filter: FilterConfig) {
        Column {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall
            )
            
            // Dropdown for selection
        }
    }
    
    @Composable
    private fun DateRangeFilter(filter: FilterConfig) {
        Column {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall
            )
            
            // DatePicker for range
        }
    }
    
    @Composable
    private fun ToggleFilter(filter: FilterConfig) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            
            Switch(
                checked = false,
                onCheckedChange = { }
            )
        }
    }
}
```

### FilterState

```kotlin
class FilterState {
    private val values = mutableMapOf<String, Any?>()
    
    fun setValue(field: String, value: Any?) {
        values[field] = value
    }
    
    fun getValue(field: String): Any? {
        return values[field]
    }
    
    fun getValues(): Map<String, Any?> {
        return values.toMap()
    }
    
    fun clear() {
        values.clear()
    }
}
```

### FilterApplier

```kotlin
class FilterApplier {
    
    fun apply(filter: FilterConfig, value: Any?) {
        // Apply filter to the list
    }
    
    fun clear() {
        // Clear all the filters
    }
}
```

### FilterValidator

```kotlin
class FilterValidator {
    
    fun validate(state: FilterState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        state.getValues().forEach { (field, value) ->
            // Validate each filter
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
}

data class ValidationResult(
    val isValid: Boolean,
    val errors: List<ValidationError>
)

data class ValidationError(
    val field: String,
    val message: String
)
```

## UI integration

```kotlin
@Composable
fun FilterScreen(
    viewModel: FilterViewModel = koinViewModel()
) {
    val filters by viewModel.filters.collectAsState()
    val filterValues by viewModel.filterValues.collectAsState()
    
    Column {
        filters.forEach { filter ->
            FilterItem(
                filter = filter,
                value = filterValues[filter.field],
                onValueChange = { viewModel.apply(filter, it) }
            )
        }
        
        Button(
            onClick = { viewModel.clear() }
        ) {
            Text("Clear filters")
        }
    }
}
```

## Error handling

```kotlin
sealed class FilterException(message: String) : Exception(message) {
    class InvalidFilter(message: String) : FilterException(message)
    class ApplyFailed(message: String) : FilterException(message)
    class ValidationFailed(message: String) : FilterException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **App:** < 10ms
- **Validation:** < 5ms

### Optimizations

1. **state cache** - state in memory
2. **incremental app** - apply only changes
3. **efficient validation** - validation optimized

## Security

1. **values validation** - values valid
2. **size limit** - values < 1KB
3. **HTML escape** - avoid XSS

## Next steps

1. Implement `MiniAppFilter`
2. Implement `FilterRenderer`
3. Implement `FilterState`
4. Implement `FilterApplier`
5. Implement `FilterValidator`
6. Tests unitarios
