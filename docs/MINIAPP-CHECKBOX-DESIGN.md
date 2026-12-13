# Design: MiniAppCheckbox

## Overview

The MiniAppCheckbox manages the checkboxes for mini-apps. It provides verification checkboxes for boolean values with labels custom.

## Responsibilities

1. **Render** checkboxes defined in YAML
2. **Manage** state checkbox
3. **Validate** values checkbox
4. **Notify** changes checkbox

## Architecture

```
MiniAppCheckbox
├── CheckboxRenderer (checkboxe renderer)
├── CheckboxState (state checkbox)
├── CheckboxValidator (checkboxe validator)
└── CheckboxNotifier (checkboxe notifier)
```

## Flow checkbox

```
1. MiniAppCheckbox.render(field)
   └── CheckboxRenderer.render(field)
       └── Show checkbox
       └── Apply state
       └── Return CheckboxView
   
2. MiniAppCheckbox.toggle()
   └── CheckboxState.toggle()
       └── Change state
       └── Notify change
```

## Components

### MiniAppCheckbox

```kotlin
class MiniAppCheckbox(
    private val renderer: CheckboxRenderer,
    private val state: CheckboxState,
    private val validator: CheckboxValidator,
    private val notifier: CheckboxNotifier
) {
    /**
     * Renders a checkbox.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Changes the checkbox state.
     */
    fun toggle() {
        state.toggle()
        notifier.notifyChanged(state.isChecked())
    }
    
    /**
     * Sets the checkbox state.
     */
    fun setChecked(checked: Boolean) {
        state.setChecked(checked)
        notifier.notifyChanged(checked)
    }
    
    /**
     * Checks if the checkbox is marcado.
     */
    fun isChecked(): Boolean {
        return state.isChecked()
    }
    
    /**
     * Validates the checkbox state.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### CheckboxRenderer

```kotlin
class CheckboxRenderer {
    
    @Composable
    fun Render(field: Field) {
        var checked by remember { mutableStateOf(field.default?.toBoolean() ?: false) }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { checked = it }
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Text(
                text = field.label,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
```

### CheckboxState

```kotlin
class CheckboxState {
    private var checked = false
    
    fun toggle() {
        checked = !checked
    }
    
    fun setChecked(checked: Boolean) {
        this.checked = checked
    }
    
    fun isChecked(): Boolean {
        return checked
    }
}
```

### CheckboxValidator

```kotlin
class CheckboxValidator {
    
    fun validate(state: CheckboxState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // The checkboxes do not require validation extra
        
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

### CheckboxNotifier

```kotlin
class CheckboxNotifier {
    
    fun notifyChanged(checked: Boolean) {
        // Notify change state
    }
}
```

## UI integration

```kotlin
@Composable
fun CheckboxScreen(
    viewModel: CheckboxViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppCheckbox.Render(field)
        }
    }
}
```

## Error handling

```kotlin
sealed class CheckboxException(message: String) : Exception(message) {
    class InvalidState(message: String) : CheckboxException(message)
    class ValidationFailed(message: String) : CheckboxException(message)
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

1. Implement `MiniAppCheckbox`
2. Implement `CheckboxRenderer`
3. Implement `CheckboxState`
4. Implement `CheckboxValidator`
5. Implement `CheckboxNotifier`
6. Tests unitarios
