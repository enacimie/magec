# Diseño: MiniAppSnackbar

## Visión general

El MiniAppSnackbar es el componente que gestiona los snackbars de las mini-apps. Proporciona notificaciones temporales con acciones opcionales.

## Responsabilidades

1. **Mostrar** snackbars definidos en YAML
2. **Gestionar** duración de snackbars
3. **Manejar** acciones de snackbar
4. **Notificar** cambios de snackbar

## Arquitectura

```
MiniAppSnackbar
├── SnackbarRenderer (renderizador de snackbars)
├── SnackbarState (estado de snackbar)
├── SnackbarActionManager (gestor de acciones)
└── SnackbarQueue (cola de snackbars)
```

## Flujo de snackbar

```
1. MiniAppSnackbar.show(snackbar)
   └── SnackbarRenderer.show(snackbar)
       └── Añadir a la cola
       └── Mostrar snackbar
       └── Iniciar timeout
       └── Retornar SnackbarView
   
2. MiniAppSnackbar.dismiss()
   └── SnackbarState.dismiss()
       └── Ocultar snackbar actual
       └── Mostrar siguiente en cola
   
3. MiniAppSnackbar.executeAction(action)
   └── SnackbarActionManager.execute(action)
       └── Ejecutar acción
       └── Cerrar snackbar
```

## Componentes

### MiniAppSnackbar

```kotlin
class MiniAppSnackbar(
    private val renderer: SnackbarRenderer,
    private val state: SnackbarState,
    private val actionManager: SnackbarActionManager,
    private val queue: SnackbarQueue
) {
    /**
     * Muestra un snackbar.
     */
    @Composable
    fun Show(snackbar: MiniAppSnackbarData) {
        renderer.Show(snackbar)
    }
    
    /**
     * Descarta el snackbar actual.
     */
    fun dismiss() {
        state.dismiss()
        queue.next()?.let { show(it) }
    }
    
    /**
     * Ejecuta una acción de snackbar.
     */
    fun executeAction(action: SnackbarAction) {
        actionManager.execute(action)
        dismiss()
    }
    
    /**
     * Verifica si hay un snackbar visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
    
    /**
     * Limpia la cola de snackbars.
     */
    fun clear() {
        queue.clear()
        state.dismiss()
    }
}
```

### SnackbarRenderer

```kotlin
class SnackbarRenderer {
    
    @Composable
    fun Show(snackbar: MiniAppSnackbarData) {
        val snackbarHostState = remember { SnackbarHostState() }
        
        LaunchedEffect(snackbar) {
            val result = snackbarHostState.showSnackbar(
                message = snackbar.message,
                actionLabel = snackbar.actionLabel,
                duration = when (snackbar.duration) {
                    SnackbarDuration.Short -> SnackbarDuration.Short
                    SnackbarDuration.Long -> SnackbarDuration.Long
                    SnackbarDuration.Indefinite -> SnackbarDuration.Indefinite
                }
            )
            
            when (result) {
                SnackbarResult.ActionPerformed -> {
                    // Ejecutar acción
                }
                SnackbarResult.Dismissed -> {
                    // Descartado
                }
            }
        }
        
        SnackbarHost(hostState = snackbarHostState)
    }
}

data class MiniAppSnackbarData(
    val message: String,
    val actionLabel: String? = null,
    val duration: SnackbarDuration = SnackbarDuration.Short,
    val action: SnackbarAction? = null
)

data class SnackbarAction(
    val label: String,
    val type: SnackbarActionType,
    val value: String? = null
)

enum class SnackbarActionType {
    NAVIGATE,
    REFRESH,
    CUSTOM
}
```

### SnackbarState

```kotlin
class SnackbarState {
    private var snackbar: MiniAppSnackbarData? = null
    private var isVisible = false
    
    fun show(snackbar: MiniAppSnackbarData) {
        this.snackbar = snackbar
        isVisible = true
    }
    
    fun dismiss() {
        snackbar = null
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
    
    fun getSnackbar(): MiniAppSnackbarData? {
        return snackbar
    }
}
```

### SnackbarActionManager

```kotlin
class SnackbarActionManager(
    private val navController: NavController
) {
    fun execute(action: SnackbarAction) {
        when (action.type) {
            SnackbarActionType.NAVIGATE -> navController.navigate(action.value ?: "")
            SnackbarActionType.REFRESH -> { /* Recargar */ }
            SnackbarActionType.CUSTOM -> { /* Acción personalizada */ }
        }
    }
}
```

### SnackbarQueue

```kotlin
class SnackbarQueue {
    private val queue = mutableListOf<MiniAppSnackbarData>()
    
    fun add(snackbar: MiniAppSnackbarData) {
        queue.add(snackbar)
    }
    
    fun next(): MiniAppSnackbarData? {
        return if (queue.isNotEmpty()) queue.removeAt(0) else null
    }
    
    fun clear() {
        queue.clear()
    }
    
    fun isEmpty(): Boolean {
        return queue.isEmpty()
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SnackbarScreen(
    viewModel: SnackbarViewModel = koinViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        // Contenido
    }
}
```

## Manejo de errores

```kotlin
sealed class SnackbarException(message: String) : Exception(message) {
    class InvalidSnackbar(message: String) : SnackbarException(message)
    class ActionFailed(message: String) : SnackbarException(message)
    class QueueFull(message: String) : SnackbarException(message)
}
```

## Rendimiento

### Objetivos

- **Mostrado:** < 16ms
- **Acción:** < 10ms
- **Cola:** < 1ms

### Optimizaciones

1. **Cola eficiente** — cola en memoria
2. **Renderizado condicional** — solo renderizar si está visible
3. **Timeout automático** — descartar automáticamente

## Seguridad

1. **Validación de snackbar** — snackbar válido
2. **Validación de acción** — acción válida
3. **Escape de HTML** — evitar XSS en mensajes

## Próximos pasos

1. Implementar `MiniAppSnackbar`
2. Implementar `SnackbarRenderer`
3. Implementar `SnackbarState`
4. Implementar `SnackbarActionManager`
5. Implementar `SnackbarQueue`
6. Tests unitarios
