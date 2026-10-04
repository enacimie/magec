# Diseño: MiniAppBottomSheet

## Visión general

El MiniAppBottomSheet es el componente que gestiona los bottom sheets de las mini-apps. Proporciona paneles deslizantes desde la parte inferior con contenido personalizable.

## Responsabilidades

1. **Renderizar** bottom sheets definidos en YAML
2. **Gestionar** estado de bottom sheet
3. **Manejar** acciones de bottom sheet
4. **Animar** apertura y cierre

## Arquitectura

```
MiniAppBottomSheet
├── BottomSheetRenderer (renderizador de bottom sheets)
├── BottomSheetState (estado de bottom sheet)
├── BottomSheetActionManager (gestor de acciones)
└── BottomSheetAnimationManager (gestor de animación)
```

## Flujo de bottom sheet

```
1. MiniAppBottomSheet.show(sheet)
   └── BottomSheetRenderer.show(sheet)
       └── Mostrar bottom sheet
       └── Animar apertura
       └── Retornar BottomSheetView
   
2. MiniAppBottomSheet.dismiss()
   └── BottomSheetState.dismiss()
       └── Animar cierre
       └── Ocultar bottom sheet
   
3. MiniAppBottomSheet.executeAction(action)
   └── BottomSheetActionManager.execute(action)
       └── Ejecutar acción
       └── Cerrar bottom sheet
```

## Componentes

### MiniAppBottomSheet

```kotlin
class MiniAppBottomSheet(
    private val renderer: BottomSheetRenderer,
    private val state: BottomSheetState,
    private val actionManager: BottomSheetActionManager,
    private val animationManager: BottomSheetAnimationManager
) {
    /**
     * Muestra un bottom sheet.
     */
    @Composable
    fun Show(sheet: MiniAppBottomSheetData) {
        renderer.Show(sheet)
    }
    
    /**
     * Descarta el bottom sheet.
     */
    fun dismiss() {
        state.dismiss()
    }
    
    /**
     * Ejecuta una acción de bottom sheet.
     */
    fun executeAction(action: BottomSheetAction) {
        actionManager.execute(action)
        dismiss()
    }
    
    /**
     * Verifica si hay un bottom sheet visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}
```

### BottomSheetRenderer

```kotlin
class BottomSheetRenderer {
    
    @Composable
    fun Show(sheet: MiniAppBottomSheetData) {
        val sheetState = rememberModalBottomSheetState()
        
        ModalBottomSheet(
            onDismissRequest = { },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                // Título
                sheet.title?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleMedium
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                }
                
                // Contenido
                Text(
                    text = sheet.content,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Acciones
                sheet.actions.forEach { action ->
                    Button(
                        onClick = { /* Ejecutar acción */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(action.label)
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

data class MiniAppBottomSheetData(
    val title: String? = null,
    val content: String,
    val actions: List<BottomSheetAction> = emptyList()
)

data class BottomSheetAction(
    val label: String,
    val type: BottomSheetActionType,
    val value: String? = null
)

enum class BottomSheetActionType {
    CONFIRM,
    CANCEL,
    CUSTOM
}
```

### BottomSheetState

```kotlin
class BottomSheetState {
    private var sheet: MiniAppBottomSheetData? = null
    private var isVisible = false
    
    fun show(sheet: MiniAppBottomSheetData) {
        this.sheet = sheet
        isVisible = true
    }
    
    fun dismiss() {
        sheet = null
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
    
    fun getSheet(): MiniAppBottomSheetData? {
        return sheet
    }
}
```

### BottomSheetActionManager

```kotlin
class BottomSheetActionManager {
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
    
    fun execute(action: BottomSheetAction) {
        when (action.type) {
            BottomSheetActionType.CONFIRM -> onConfirm?.invoke()
            BottomSheetActionType.CANCEL -> onCancel?.invoke()
            BottomSheetActionType.CUSTOM -> onCustom?.invoke(action.value)
        }
    }
}
```

### BottomSheetAnimationManager

```kotlin
class BottomSheetAnimationManager {
    
    fun getEnterAnimation(): EnterTransition {
        return slideInVertically(initialOffsetY = { it })
    }
    
    fun getExitAnimation(): ExitTransition {
        return slideOutVertically(targetOffsetY = { it })
    }
}
```

## Integración con UI

```kotlin
@Composable
fun BottomSheetScreen(
    viewModel: BottomSheetViewModel = koinViewModel()
) {
    val sheet by viewModel.sheet.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible && sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismiss() }
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                sheet!!.title?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                
                Text(
                    text = sheet!!.content,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                sheet!!.actions.forEach { action ->
                    Button(
                        onClick = { viewModel.executeAction(action) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(action.label)
                    }
                }
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class BottomSheetException(message: String) : Exception(message) {
    class InvalidSheet(message: String) : BottomSheetException(message)
    class ActionFailed(message: String) : BottomSheetException(message)
    class AnimationFailed(message: String) : BottomSheetException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Animación:** < 300ms
- **Acción:** < 10ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado condicional** — solo renderizar si está visible
3. **Animación eficiente** — animación optimizada

## Seguridad

1. **Validación de sheet** — sheet válido
2. **Validación de acción** — acción válida
3. **Escape de HTML** — evitar XSS en contenido

## Próximos pasos

1. Implementar `MiniAppBottomSheet`
2. Implementar `BottomSheetRenderer`
3. Implementar `BottomSheetState`
4. Implementar `BottomSheetActionManager`
5. Implementar `BottomSheetAnimationManager`
6. Tests unitarios
