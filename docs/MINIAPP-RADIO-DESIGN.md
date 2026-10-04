# Diseño: MiniAppRadio

## Visión general

El MiniAppRadio es el componente que gestiona los botones de radio de las mini-apps. Proporciona selección única entre múltiples opciones.

## Responsabilidades

1. **Renderizar** botones de radio definidos en YAML
2. **Gestionar** selección única
3. **Validar** selección de radio
4. **Notificar** cambios de selección

## Arquitectura

```
MiniAppRadio
├── RadioRenderer (renderizador de radios)
├── RadioState (estado de radio)
├── RadioValidator (validador de radios)
└── RadioNotifier (notificador de radios)
```

## Flujo de radio

```
1. MiniAppRadio.render(field)
   └── RadioRenderer.render(field)
       └── Mostrar opciones
       └── Aplicar selección
       └── Retornar RadioView
   
2. MiniAppRadio.select(option)
   └── RadioState.select(option)
       └── Establecer selección
       └── Notificar cambio
```

## Componentes

### MiniAppRadio

```kotlin
class MiniAppRadio(
    private val renderer: RadioRenderer,
    private val state: RadioState,
    private val validator: RadioValidator,
    private val notifier: RadioNotifier
) {
    /**
     * Renderiza un grupo de radio.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Selecciona una opción.
     */
    fun select(option: String) {
        state.select(option)
        notifier.notifyChanged(option)
    }
    
    /**
     * Obtiene la opción seleccionada.
     */
    fun getSelected(): String? {
        return state.getSelected()
    }
    
    /**
     * Valida la selección.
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
        // Notificar cambio de selección
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class RadioException(message: String) : Exception(message) {
    class InvalidSelection(message: String) : RadioException(message)
    class ValidationFailed(message: String) : RadioException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Selección:** < 1ms
- **Validación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Validación mínima** — validación optimizada

## Seguridad

1. **Validación de selección** — selección válida
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppRadio`
2. Implementar `RadioRenderer`
3. Implementar `RadioState`
4. Implementar `RadioValidator`
5. Implementar `RadioNotifier`
6. Tests unitarios
