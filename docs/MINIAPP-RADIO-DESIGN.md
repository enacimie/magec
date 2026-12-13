# Design: MiniAppRadio

## Overview

The MiniAppRadio manages buttons radius for mini-apps. It provides selection only between multiple options.

## Responsibilities

1. **Render** buttons radius defined in YAML
2. **Manage** selection only
3. **Validate** selection radius
4. **Notify** selection changes

## Architecture

```
MiniAppRadio
├── RadioRenderer (radii renderer)
├── RadioState (state radius)
├── RadioValidator (radii validator)
└── RadioNotifier (radii notifier)
```

## Flow radius

```
1. MiniAppRadio.render(field)
   └── RadioRenderer.render(field)
       └── Show options
       └── Apply selection
       └── Return RadioView
   
2. MiniAppRadio.select(option)
   └── RadioState.select(option)
       └── Set selection
       └── Notify change
```

## Components

### MiniAppRadio

```kotlin
class MiniAppRadio(
    private val renderer: RadioRenderer,
    private val state: RadioState,
    private val validator: RadioValidator,
    private val notifier: RadioNotifier
) {
    /**
     * Renders a grupo radius.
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
        notifier.notifyChanged(option)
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

### RadioRenderer

```kotlin
class RadioRenderer {
    
    @Composable
    fun Render(field: Field) {
        var selectedOption by remember { mutableStateOf("") }
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = field.label,
                style = MaterialTheme.typography.bodyLarge
            )
            
            field.values?.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selectedOption == option,
                            onClick = { selectedOption = option }
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedOption == option,
                        onClick = { selectedOption = option }
                    )
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
```

### RadioState

```kotlin
class RadioState {
    private var selected: String? = null
    
    fun select(option: String) {
        selected = option
    }
    
    fun getSelected(): String? {
        return selected
    }
    
    fun clear() {
        selected = null
    }
}
```

### RadioValidator

```kotlin
class RadioValidator {
    
    fun validate(state: RadioState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        val selected = state.getSelected()
        if (selected == null) {
            errors.add(ValidationError(
                field = "radio",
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

### RadioNotifier

```kotlin
class RadioNotifier {
    
    fun notifyChanged(selected: String) {
        // Notify selection change
    }
}
```

## UI integration

```kotlin
@Composable
fun RadioScreen(
    viewModel: RadioViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppRadio.Render(field)
        }
    }
}
```

## Error handling

```kotlin
sealed class RadioException(message: String) : Exception(message) {
    class InvalidSelection(message: String) : RadioException(message)
    class ValidationFailed(message: String) : RadioException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Selection:** < 1ms
- **Validation:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **minimal validation** - validation optimized

## Security

1. **selection validation** - selection valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppRadio`
2. Implement `RadioRenderer`
3. Implement `RadioState`
4. Implement `RadioValidator`
5. Implement `RadioNotifier`
6. Tests unitarios
