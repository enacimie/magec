# Design: MiniAppSlider

## Overview

The MiniAppSlider manages the sliders for mini-apps. It provides values selection in a range with labels custom.

## Responsibilities

1. **Render** sliders defined in YAML
2. **Manage** value slider
3. **Validate** values slider
4. **Notify** value changes

## Architecture

```
MiniAppSlider
├── SliderRenderer (slider renderer)
├── SliderState (state slider)
├── SliderValidator (slider validator)
└── SliderNotifier (slider notifier)
```

## Flow slider

```
1. MiniAppSlider.render(field)
   └── SliderRenderer.render(field)
       └── Show slider
       └── Apply range
       └── Return SliderView
   
2. MiniAppSlider.setValue(value)
   └── SliderState.setValue(value)
       └── Set value
       └── Notify change
```

## Components

### MiniAppSlider

```kotlin
class MiniAppSlider(
    private val renderer: SliderRenderer,
    private val state: SliderState,
    private val validator: SliderValidator,
    private val notifier: SliderNotifier
) {
    /**
     * Renders a slider.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Sets the slider value.
     */
    fun setValue(value: Float) {
        state.setValue(value)
        notifier.notifyChanged(value)
    }
    
    /**
     * Returns the slider value.
     */
    fun getValue(): Float {
        return state.getValue()
    }
    
    /**
     * Validates the slider value.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### SliderRenderer

```kotlin
class SliderRenderer {
    
    @Composable
    fun Render(field: Field) {
        var sliderValue by remember { mutableStateOf(0f) }
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = field.label,
                style = MaterialTheme.typography.bodyLarge
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                valueRange = 0f..100f,
                steps = 10
            )
            
            Text(
                text = "Value: ${sliderValue.toInt()}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
```

### SliderState

```kotlin
class SliderState {
    private var value: Float = 0f
    
    fun setValue(value: Float) {
        this.value = value
    }
    
    fun getValue(): Float {
        return value
    }
}
```

### SliderValidator

```kotlin
class SliderValidator {
    
    fun validate(state: SliderState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        val value = state.getValue()
        if (value < 0 || value > 100) {
            errors.add(ValidationError(
                field = "slider",
                message = "Value must be between 0 and 100"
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

### SliderNotifier

```kotlin
class SliderNotifier {
    
    fun notifyChanged(value: Float) {
        // Notify value change
    }
}
```

## UI integration

```kotlin
@Composable
fun SliderScreen(
    viewModel: SliderViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppSlider.Render(field)
        }
    }
}
```

## Error handling

```kotlin
sealed class SliderException(message: String) : Exception(message) {
    class InvalidValue(message: String) : SliderException(message)
    class ValidationFailed(message: String) : SliderException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **value change:** < 1ms
- **Validation:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **minimal validation** - validation optimized

## Security

1. **value validation** - value valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppSlider`
2. Implement `SliderRenderer`
3. Implement `SliderState`
4. Implement `SliderValidator`
5. Implement `SliderNotifier`
6. Tests unitarios
