# Diseño: MiniAppSlider

## Visión general

El MiniAppSlider es el componente que gestiona los sliders de las mini-apps. Proporciona selección de valores en un rango con etiquetas personalizadas.

## Responsabilidades

1. **Renderizar** sliders definidos en YAML
2. **Gestionar** valor de slider
3. **Validar** valores de slider
4. **Notificar** cambios de valor

## Arquitectura

```
MiniAppSlider
├── SliderRenderer (renderizador de sliders)
├── SliderState (estado de slider)
├── SliderValidator (validador de sliders)
└── SliderNotifier (notificador de sliders)
```

## Flujo de slider

```
1. MiniAppSlider.render(field)
   └── SliderRenderer.render(field)
       └── Mostrar slider
       └── Aplicar rango
       └── Retornar SliderView
   
2. MiniAppSlider.setValue(value)
   └── SliderState.setValue(value)
       └── Establecer valor
       └── Notificar cambio
```

## Componentes

### MiniAppSlider

```kotlin
class MiniAppSlider(
    private val renderer: SliderRenderer,
    private val state: SliderState,
    private val validator: SliderValidator,
    private val notifier: SliderNotifier
) {
    /**
     * Renderiza un slider.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Establece el valor del slider.
     */
    fun setValue(value: Float) {
        state.setValue(value)
        notifier.notifyChanged(value)
    }
    
    /**
     * Obtiene el valor del slider.
     */
    fun getValue(): Float {
        return state.getValue()
    }
    
    /**
     * Valida el valor del slider.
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
        // Notificar cambio de valor
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class SliderException(message: String) : Exception(message) {
    class InvalidValue(message: String) : SliderException(message)
    class ValidationFailed(message: String) : SliderException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Cambio de valor:** < 1ms
- **Validación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Validación mínima** — validación optimizada

## Seguridad

1. **Validación de valor** — valor válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppSlider`
2. Implementar `SliderRenderer`
3. Implementar `SliderState`
4. Implementar `SliderValidator`
5. Implementar `SliderNotifier`
6. Tests unitarios
