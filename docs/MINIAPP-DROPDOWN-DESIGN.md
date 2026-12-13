# Design: MiniAppDropdown

## Overview

The MiniAppDropdown manages the dropdowns for mini-apps. It provides options selection with search and filtering.

## Responsibilities

1. **Render** dropdowns defined in YAML
2. **Manage** dropdown options
3. **Search** options in dropdown
4. **Validate** dropdown selection

## Architecture

```
MiniAppDropdown
├── DropdownRenderer (dropdown renderer)
├── DropdownState (dropdown state)
├── DropdownSearch (options searcher)
└── DropdownValidator (dropdown validator)
```

## dropdown Flow

```
1. MiniAppDropdown.render(field)
   └── DropdownRenderer.render(field)
       └── Get options
       └── Render dropdown
       └── Return DropdownView
   
2. MiniAppDropdown.select(option)
   └── DropdownState.select(option)
       └── Set value
       └── Notify change
   
3. MiniAppDropdown.search(query)
   └── DropdownSearch.search(query)
       └── Filter options
       └── Return options filtradas
```

## Components

### MiniAppDropdown

```kotlin
class MiniAppDropdown(
    private val renderer: DropdownRenderer,
    private val state: DropdownState,
    private val search: DropdownSearch,
    private val validator: DropdownValidator
) {
    /**
     * Renders a dropdown.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Selects an option.
     */
    fun select(option: String) {
        state.select(option)
    }
    
    /**
     * Searches options.
     */
    fun search(query: String): List<String> {
        return search.search(query)
    }
    
    /**
     * Returns the option selected.
     */
    fun getSelected(): String? {
        return state.getSelected()
    }
    
    /**
     * Validates the selection.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### DropdownRenderer

```kotlin
class DropdownRenderer {
    
    @Composable
    fun Render(field: Field) {
        var expanded by remember { mutableStateOf(false) }
        var selectedOption by remember { mutableStateOf("") }
        
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = selectedOption,
                onValueChange = { },
                readOnly = true,
                label = { Text(field.label) },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                modifier = Modifier.menuAnchor()
            )
            
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                field.values?.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            selectedOption = option
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
```

### DropdownState

```kotlin
class DropdownState {
    private var selected: String? = null
    private var options: List<String> = emptyList()
    
    fun select(option: String) {
        selected = option
    }
    
    fun getSelected(): String? {
        return selected
    }
    
    fun setOptions(options: List<String>) {
        this.options = options
    }
    
    fun getOptions(): List<String> {
        return options
    }
    
    fun clear() {
        selected = null
    }
}
```

### DropdownSearch

```kotlin
class DropdownSearch {
    
    fun search(query: String): List<String> {
        // Search options per query
        return emptyList()
    }
}
```

### DropdownValidator

```kotlin
class DropdownValidator {
    
    fun validate(state: DropdownState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        val selected = state.getSelected()
        if (selected == null) {
            errors.add(ValidationError(
                field = "dropdown",
                message = "Selection is required"
            ))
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
fun DropdownScreen(
    viewModel: DropdownViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppDropdown.Render(field)
        }
    }
}
```

## Error handling

```kotlin
sealed class DropdownException(message: String) : Exception(message) {
    class InvalidSelection(message: String) : DropdownException(message)
    class SearchFailed(message: String) : DropdownException(message)
    class ValidationFailed(message: String) : DropdownException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Search:** < 5ms
- **Validation:** < 1ms

### Optimizations

1. **options cache** - options in memory
2. **efficient search** - search optimized
3. **incremental validation** - validate only changes

## Security

1. **selection validation** - selection valid
2. **options validation** - options valid
3. **HTML escape** - avoid XSS in options

## Next steps

1. Implement `MiniAppDropdown`
2. Implement `DropdownRenderer`
3. Implement `DropdownState`
4. Implement `DropdownSearch`
5. Implement `DropdownValidator`
6. Tests unitarios
