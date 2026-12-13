# Design: MiniAppToggle

## Overview

The MiniAppToggle manages the toggles for mini-apps. It provides switches for boolean values with labels custom.

## Responsibilities

1. **Render** toggles defined in YAML
2. **Manage** state toggle
3. **Validate** values toggle
4. **Notify** changes toggle

## Architecture

```
MiniAppToggle
├── ToggleRenderer (toggle renderer)
├── ToggleState (state toggle)
├── ToggleValidator (toggle validator)
└── ToggleNotifier (toggle notifier)
```

## Flow toggle

```
1. MiniAppToggle.render(field)
   └── ToggleRenderer.render(field)
       └── Show toggle
       └── Apply state
       └── Return ToggleView
   
2. MiniAppToggle.toggle()
   └── ToggleState.toggle()
       └── Change state
       └── Notify change
```

## Components

### MiniAppToggle

```kotlin
class MiniAppToggle(
    private val renderer: ToggleRenderer,
    private val state: ToggleState,
    private val validator: ToggleValidator,
    private val notifier: ToggleNotifier
) {
    /**
     * Renders a toggle.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Changes the toggle state.
     */
    fun toggle() {
        state.toggle()
        notifier.notifyChanged(state.isEnabled())
    }
    
    /**
     * Sets the toggle state.
     */
    fun setEnabled(enabled: Boolean) {
        state.setEnabled(enabled)
        notifier.notifyChanged(enabled)
    }
    
    /**
     * Checks if the toggle is enabled.
     */
    fun isEnabled(): Boolean {
        return state.isEnabled()
    }
    
    /**
     * Validates the toggle state.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### ToggleRenderer

```kotlin
class ToggleRenderer {
    
    @Composable
    fun Render(field: Field) {
        var checked by remember { mutableStateOf(field.default?.toBoolean() ?: false) }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = field.label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            
            Switch(
                checked = checked,
                onCheckedChange = { checked = it }
            )
        }
    }
}
```

### ToggleState

```kotlin
class ToggleState {
    private var enabled = false
    
    fun toggle() {
        enabled = !enabled
    }
    
    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
    
    fun isEnabled(): Boolean {
        return enabled
    }
}
```

### ToggleValidator

```kotlin
class ToggleValidator {
    
    fun validate(state: ToggleState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // The toggles do not require validation extra
        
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

### ToggleNotifier

```kotlin
class ToggleNotifier {
    
    fun notifyChanged(enabled: Boolean) {
        // Notify change state
    }
}
```

## UI integration

```kotlin
@Composable
fun ToggleScreen(
    viewModel: ToggleViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppToggle.Render(field)
        }
    }
}
```

## Error handling

```kotlin
sealed class ToggleException(message: String) : Exception(message) {
    class InvalidState(message: String) : ToggleException(message)
    class ValidationFailed(message: String) : ToggleException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Toggle:** < 1ms
- **Validation:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **minimal validation** - validation optimized

## Security

1. **Validation state** - state valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppToggle`
2. Implement `ToggleRenderer`
3. Implement `ToggleState`
4. Implement `ToggleValidator`
5. Implement `ToggleNotifier`
6. Tests unitarios
