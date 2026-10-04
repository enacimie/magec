# Diseño: MiniAppDialog

## Visión general

El MiniAppDialog es el componente que gestiona los diálogos de las mini-apps. Proporciona diálogos modales con acciones, confirmaciones y formularios.

## Responsabilidades

1. **Renderizar** diálogos definidos en YAML
2. **Gestionar** acciones de diálogo
3. **Validar** datos de diálogo
4. **Manejar** cierre de diálogo

## Arquitectura

```
MiniAppDialog
├── DialogRenderer (renderizador de diálogos)
├── DialogState (estado de diálogo)
├── DialogActionManager (gestor de acciones)
└── DialogValidator (validador de diálogos)
```

## Flujo de diálogo

```
1. MiniAppDialog.show(dialog)
   └── DialogRenderer.show(dialog)
       └── Mostrar título
       └── Mostrar mensaje
       └── Mostrar acciones
       └── Retornar DialogView
   
2. MiniAppDialog.executeAction(action)
   └── DialogActionManager.execute(action)
       └── Aceptar
       └── Cancelar
       └── Personalizado
   
3. MiniAppDialog.dismiss()
   └── DialogState.dismiss()
       └── Ocultar diálogo
       └── Limpiar estado
```

## Componentes

### MiniAppDialog

```kotlin
class MiniAppDialog(
    private val renderer: DialogRenderer,
    private val state: DialogState,
    private val actionManager: DialogActionManager,
    private val validator: DialogValidator
) {
    /**
     * Muestra un diálogo.
     */
    @Composable
    fun Show(dialog: MiniAppDialogData) {
        renderer.Show(dialog)
    }
    
    /**
     * Ejecuta una acción de diálogo.
     */
    fun executeAction(action: DialogAction) {
        actionManager.execute(action)
    }
    
    /**
     * Descarta el diálogo.
     */
    fun dismiss() {
        state.dismiss()
    }
    
    /**
     * Verifica si hay un diálogo visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
    
    /**
     * Valida los datos del diálogo.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### DialogRenderer

```kotlin
class DialogRenderer {
    
    @Composable
    fun Show(dialog: MiniAppDialogData) {
        AlertDialog(
            onDismissRequest = { },
            title = {
                Text(
                    text = dialog.title,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = dialog.message,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { /* Aceptar */ }
                ) {
                    Text(dialog.confirmText ?: "OK")
                }
            },
            dismissButton = dialog.cancelText?.let {
                {
                    TextButton(
                        onClick = { /* Cancelar */ }
                    ) {
                        Text(it)
                    }
                }
            }
        )
    }
}

data class MiniAppDialogData(
    val title: String,
    val message: String,
    val confirmText: String? = null,
    val cancelText: String? = null,
    val actions: List<DialogAction>? = null
)

data class DialogAction(
    val label: String,
    val type: DialogActionType,
    val value: String? = null
)

enum class DialogActionType {
    CONFIRM,
    CANCEL,
    CUSTOM
}
```

### DialogState

```kotlin
class DialogState {
    private var dialog: MiniAppDialogData? = null
    private var isVisible = false
    
    fun show(dialog: MiniAppDialogData) {
        this.dialog = dialog
        isVisible = true
    }
    
    fun dismiss() {
        dialog = null
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
    
    fun getDialog(): MiniAppDialogData? {
        return dialog
    }
}
```

### DialogActionManager

```kotlin
class DialogActionManager {
    private var onConfirm: (() -> Unit)? = null
    private var onCancel: (() -> Unit)? = null
    private var onCustom: ((String?) -> Unit)? = null
    
    fun setOnConfirm(action: () -> Unit) {
        onConfirm = action
    }
    
    fun setOnCancel(action: () -> Unit) {
        onCancel = action
    }
    
    fun setOnCustom(action: (String?) -> Unit) {
        onCustom = action
    }
    
    fun execute(action: DialogAction) {
        when (action.type) {
            DialogActionType.CONFIRM -> onConfirm?.invoke()
            DialogActionType.CANCEL -> onCancel?.invoke()
            DialogActionType.CUSTOM -> onCustom?.invoke(action.value)
        }
    }
}
```

### DialogValidator

```kotlin
class DialogValidator {
    
    fun validate(state: DialogState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        val dialog = state.getDialog()
        if (dialog == null) {
            errors.add(ValidationError(
                field = "dialog",
                message = "No dialog data"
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

## Integración con UI

```kotlin
@Composable
fun DialogScreen(
    viewModel: DialogViewModel = koinViewModel()
) {
    val dialog by viewModel.dialog.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible && dialog != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismiss() },
            title = { Text(dialog!!.title) },
            text = { Text(dialog!!.message) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.executeAction(DialogAction("OK", DialogActionType.CONFIRM)) }
                ) {
                    Text("OK")
                }
            }
        )
    }
}
```

## Manejo de errores

```kotlin
sealed class DialogException(message: String) : Exception(message) {
    class InvalidDialog(message: String) : DialogException(message)
    class ActionFailed(message: String) : DialogException(message)
    class ValidationFailed(message: String) : DialogException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Ejecución de acción:** < 10ms
- **Validación:** < 5ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado condicional** — solo renderizar si está visible
3. **Validación eficiente** — validación optimizada

## Seguridad

1. **Validación de diálogo** — diálogo válido
2. **Validación de acción** — acción válida
3. **Escape de HTML** — evitar XSS en mensajes

## Próximos pasos

1. Implementar `MiniAppDialog`
2. Implementar `DialogRenderer`
3. Implementar `DialogState`
4. Implementar `DialogActionManager`
5. Implementar `DialogValidator`
6. Tests unitarios
