# Diseño: MiniAppToast

## Visión general

El MiniAppToast es el componente que gestiona los toasts de las mini-apps. Proporciona notificaciones breves y no intrusivas.

## Responsabilidades

1. **Mostrar** toasts definidos en YAML
2. **Gestionar** duración de toasts
3. **Posicionar** toasts en pantalla
4. **Notificar** cambios de toast

## Arquitectura

```
MiniAppToast
├── ToastRenderer (renderizador de toasts)
├── ToastState (estado de toast)
├── ToastPositionManager (gestor de posición)
└── ToastQueue (cola de toasts)
```

## Flujo de toast

```
1. MiniAppToast.show(toast)
   └── ToastRenderer.show(toast)
       └── Añadir a la cola
       └── Mostrar toast
       └── Iniciar timeout
       └── Retornar ToastView
   
2. MiniAppToast.dismiss()
   └── ToastState.dismiss()
       └── Ocultar toast actual
       └── Mostrar siguiente en cola
```

## Componentes

### MiniAppToast

```kotlin
class MiniAppToast(
    private val renderer: ToastRenderer,
    private val state: ToastState,
    private val positionManager: ToastPositionManager,
    private val queue: ToastQueue
) {
    /**
     * Muestra un toast.
     */
    @Composable
    fun Show(toast: MiniAppToastData) {
        renderer.Show(toast)
    }
    
    /**
     * Descarta el toast actual.
     */
    fun dismiss() {
        state.dismiss()
        queue.next()?.let { show(it) }
    }
    
    /**
     * Verifica si hay un toast visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
    
    /**
     * Limpia la cola de toasts.
     */
    fun clear() {
        queue.clear()
        state.dismiss()
    }
}
```

### ToastRenderer

```kotlin
class ToastRenderer {
    
    @Composable
    fun Show(toast: MiniAppToastData) {
        LaunchedEffect(toast) {
            delay(toast.durationMs)
            // Descartar automáticamente
        }
        
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = when (toast.position) {
                ToastPosition.TOP -> Alignment.TopCenter
                ToastPosition.BOTTOM -> Alignment.BottomCenter
                ToastPosition.CENTER -> Alignment.Center
            }
        ) {
            Card(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = toast.message,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

data class MiniAppToastData(
    val message: String,
    val durationMs: Long = 3000,
    val position: ToastPosition = ToastPosition.BOTTOM
)

enum class ToastPosition {
    TOP,
    BOTTOM,
    CENTER
}
```

### ToastState

```kotlin
class ToastState {
    private var toast: MiniAppToastData? = null
    private var isVisible = false
    
    fun show(toast: MiniAppToastData) {
        this.toast = toast
        isVisible = true
    }
    
    fun dismiss() {
        toast = null
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
    
    fun getToast(): MiniAppToastData? {
        return toast
    }
}
```

### ToastPositionManager

```kotlin
class ToastPositionManager {
    
    fun getPosition(position: ToastPosition): Alignment {
        return when (position) {
            ToastPosition.TOP -> Alignment.TopCenter
            ToastPosition.BOTTOM -> Alignment.BottomCenter
            ToastPosition.CENTER -> Alignment.Center
        }
    }
}
```

### ToastQueue

```kotlin
class ToastQueue {
    private val queue = mutableListOf<MiniAppToastData>()
    
    fun add(toast: MiniAppToastData) {
        queue.add(toast)
    }
    
    fun next(): MiniAppToastData? {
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
fun ToastScreen(
    viewModel: ToastViewModel = koinViewModel()
) {
    val toast by viewModel.toast.collectAsState()
    
    toast?.let {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Card(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = it.message,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ToastException(message: String) : Exception(message) {
    class InvalidToast(message: String) : ToastException(message)
    class QueueFull(message: String) : ToastException(message)
    class RenderFailed(message: String) : ToastException(message)
}
```

## Rendimiento

### Objetivos

- **Mostrado:** < 16ms
- **Timeout:** Automático
- **Cola:** < 1ms

### Optimizaciones

1. **Cola eficiente** — cola en memoria
2. **Renderizado condicional** — solo renderizar si está visible
3. **Timeout automático** — descartar automáticamente

## Seguridad

1. **Validación de toast** — toast válido
2. **Límite de tamaño** — mensaje < 1KB
3. **Escape de HTML** — evitar XSS en mensajes

## Próximos pasos

1. Implementar `MiniAppToast`
2. Implementar `ToastRenderer`
3. Implementar `ToastState`
4. Implementar `ToastPositionManager`
5. Implementar `ToastQueue`
6. Tests unitarios
