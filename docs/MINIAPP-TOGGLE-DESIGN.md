# Diseño: MiniAppToggle

## Visión general

El MiniAppToggle es el componente que gestiona los toggles de las mini-apps. Proporciona interruptores para valores booleanos con etiquetas personalizadas.

## Responsabilidades

1. **Renderizar** toggles definidos en YAML
2. **Gestionar** estado de toggle
3. **Validar** valores de toggle
4. **Notificar** cambios de toggle

## Arquitectura

```
MiniAppToggle
├── ToggleRenderer (renderizador de toggles)
├── ToggleState (estado de toggle)
├── ToggleValidator (validador de toggles)
└── ToggleNotifier (notificador de toggles)
```

## Flujo de toggle

```
1. MiniAppToggle.render(field)
   └── ToggleRenderer.render(field)
       └── Mostrar toggle
       └── Aplicar estado
       └── Retornar ToggleView
   
2. MiniAppToggle.toggle()
   └── ToggleState.toggle()
       └── Cambiar estado
       └── Notificar cambio
```

## Componentes

### MiniAppToggle

```kotlin
class MiniAppToggle(
    private val renderer: ToggleRenderer,
    private val state: ToggleState,
    private val validator: ToggleValidator,
    private val notifier: ToggleNotifier
) {
    /**
     * Renderiza un toggle.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Cambia el estado del toggle.
     */
    fun toggle() {
        state.toggle()
        notifier.notifyChanged(state.isEnabled())
    }
    
    /**
     * Establece el estado del toggle.
     */
    fun setEnabled(enabled: Boolean) {
        state.setEnabled(enabled)
        notifier.notifyChanged(enabled)
    }
    
    /**
     * Verifica si el toggle está habilitado.
     */
    fun isEnabled(): Boolean {
        return state.isEnabled()
    }
    
    /**
     * Valida el estado del toggle.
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
        
        // Los toggles no requieren validación adicional
        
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
        // Notificar cambio de estado
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class ToggleException(message: String) : Exception(message) {
    class InvalidState(message: String) : ToggleException(message)
    class ValidationFailed(message: String) : ToggleException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Toggle:** < 1ms
- **Validación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Validación mínima** — validación optimizada

## Seguridad

1. **Validación de estado** — estado válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppToggle`
2. Implementar `ToggleRenderer`
3. Implementar `ToggleState`
4. Implementar `ToggleValidator`
5. Implementar `ToggleNotifier`
6. Tests unitarios
