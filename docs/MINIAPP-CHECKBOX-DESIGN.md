# Diseño: MiniAppCheckbox

## Visión general

El MiniAppCheckbox es el componente que gestiona los checkboxes de las mini-apps. Proporciona casillas de verificación para valores booleanos con etiquetas personalizadas.

## Responsabilidades

1. **Renderizar** checkboxes definidos en YAML
2. **Gestionar** estado de checkbox
3. **Validar** valores de checkbox
4. **Notificar** cambios de checkbox

## Arquitectura

```
MiniAppCheckbox
├── CheckboxRenderer (renderizador de checkboxes)
├── CheckboxState (estado de checkbox)
├── CheckboxValidator (validador de checkboxes)
└── CheckboxNotifier (notificador de checkboxes)
```

## Flujo de checkbox

```
1. MiniAppCheckbox.render(field)
   └── CheckboxRenderer.render(field)
       └── Mostrar checkbox
       └── Aplicar estado
       └── Retornar CheckboxView
   
2. MiniAppCheckbox.toggle()
   └── CheckboxState.toggle()
       └── Cambiar estado
       └── Notificar cambio
```

## Componentes

### MiniAppCheckbox

```kotlin
class MiniAppCheckbox(
    private val renderer: CheckboxRenderer,
    private val state: CheckboxState,
    private val validator: CheckboxValidator,
    private val notifier: CheckboxNotifier
) {
    /**
     * Renderiza un checkbox.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Cambia el estado del checkbox.
     */
    fun toggle() {
        state.toggle()
        notifier.notifyChanged(state.isChecked())
    }
    
    /**
     * Establece el estado del checkbox.
     */
    fun setChecked(checked: Boolean) {
        state.setChecked(checked)
        notifier.notifyChanged(checked)
    }
    
    /**
     * Verifica si el checkbox está marcado.
     */
    fun isChecked(): Boolean {
        return state.isChecked()
    }
    
    /**
     * Valida el estado del checkbox.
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
        
        // Los checkboxes no requieren validación adicional
        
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
        // Notificar cambio de estado
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class CheckboxException(message: String) : Exception(message) {
    class InvalidState(message: String) : CheckboxException(message)
    class ValidationFailed(message: String) : CheckboxException(message)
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

1. Implementar `MiniAppCheckbox`
2. Implementar `CheckboxRenderer`
3. Implementar `CheckboxState`
4. Implementar `CheckboxValidator`
5. Implementar `CheckboxNotifier`
6. Tests unitarios
