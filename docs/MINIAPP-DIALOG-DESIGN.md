# Design: MiniAppDialog

## Overview

The MiniAppDialog manages the dialogs for mini-apps. It provides dialogs modales with actions, confirmations and forms.

## Responsibilities

1. **Render** dialogs defined in YAML
2. **Manage** dialog actions
3. **Validate** dialog data
4. **Handle** dialog close

## Architecture

```
MiniAppDialog
├── DialogRenderer (dialog renderer)
├── DialogState (dialog state)
├── DialogActionManager (manager actions)
└── DialogValidator (dialog validator)
```

## dialog Flow

```
1. MiniAppDialog.show(dialog)
   └── DialogRenderer.show(dialog)
       └── Show title
       └── Show message
       └── Show actions
       └── Return DialogView
   
2. MiniAppDialog.executeAction(action)
   └── DialogActionManager.execute(action)
       └── Aceptar
       └── Cancel
       └── Custom
   
3. MiniAppDialog.dismiss()
   └── DialogState.dismiss()
       └── Ocultar dialog
       └── Clear state
```

## Components

### MiniAppDialog

```kotlin
class MiniAppDialog(
    private val renderer: DialogRenderer,
    private val state: DialogState,
    private val actionManager: DialogActionManager,
    private val validator: DialogValidator
) {
    /**
     * Reveals a dialog.
     */
    @Composable
    fun Show(dialog: MiniAppDialogData) {
        renderer.Show(dialog)
    }
    
    /**
     * Runs a dialog action.
     */
    fun executeAction(action: DialogAction) {
        actionManager.execute(action)
    }
    
    /**
     * Discards the dialog.
     */
    fun dismiss() {
        state.dismiss()
    }
    
    /**
     * Checks if there is a dialog visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
    
    /**
     * Validates the dialog data.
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
                        onClick = { /* Cancel */ }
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

## UI integration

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

## Error handling

```kotlin
sealed class DialogException(message: String) : Exception(message) {
    class InvalidDialog(message: String) : DialogException(message)
    class ActionFailed(message: String) : DialogException(message)
    class ValidationFailed(message: String) : DialogException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Action execution:** < 10ms
- **Validation:** < 5ms

### Optimizations

1. **state cache** - state in memory
2. **conditional rendering** - only render if is visible
3. **efficient validation** - validation optimized

## Security

1. **dialog validation** - dialog valid
2. **Validation action** - action valid
3. **HTML escape** - avoid XSS in messages

## Next steps

1. Implement `MiniAppDialog`
2. Implement `DialogRenderer`
3. Implement `DialogState`
4. Implement `DialogActionManager`
5. Implement `DialogValidator`
6. Tests unitarios
