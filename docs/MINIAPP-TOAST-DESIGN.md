# Design: MiniAppToast

## Overview

The MiniAppToast manages the toasts for mini-apps. It provides notifications brief and no intrusive.

## Responsibilities

1. **Show** toasts defined in YAML
2. **Manage** duration toasts
3. **Position** toasts on screen
4. **Notify** toast changes

## Architecture

```
MiniAppToast
├── ToastRenderer (renderer toasts)
├── ToastState (toast state)
├── ToastPositionManager (position manager)
└── ToastQueue (cola toasts)
```

## toast Flow

```
1. MiniAppToast.show(toast)
   └── ToastRenderer.show(toast)
       └── Add to the cola
       └── Show toast
       └── Start timeout
       └── Return ToastView
   
2. MiniAppToast.dismiss()
   └── ToastState.dismiss()
       └── Ocultar toast current
       └── Show next in cola
```

## Components

### MiniAppToast

```kotlin
class MiniAppToast(
    private val renderer: ToastRenderer,
    private val state: ToastState,
    private val positionManager: ToastPositionManager,
    private val queue: ToastQueue
) {
    /**
     * Reveals a toast.
     */
    @Composable
    fun Show(toast: MiniAppToastData) {
        renderer.Show(toast)
    }
    
    /**
     * Discards the toast current.
     */
    fun dismiss() {
        state.dismiss()
        queue.next()?.let { show(it) }
    }
    
    /**
     * Checks if there is a toast visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
    
    /**
     * Clears the cola toasts.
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
            // Discard automatically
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

## UI integration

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

## Error handling

```kotlin
sealed class ToastException(message: String) : Exception(message) {
    class InvalidToast(message: String) : ToastException(message)
    class QueueFull(message: String) : ToastException(message)
    class RenderFailed(message: String) : ToastException(message)
}
```

## Performance

### Objetivos

- **Shown:** < 16ms
- **Timeout:** Automatic
- **Cola:** < 1ms

### Optimizations

1. **efficient cola** - cola in memory
2. **conditional rendering** - only render if is visible
3. **automatic timeout** - discard automatically

## Security

1. **toast validation** - toast valid
2. **size limit** - message < 1KB
3. **HTML escape** - avoid XSS in messages

## Next steps

1. Implement `MiniAppToast`
2. Implement `ToastRenderer`
3. Implement `ToastState`
4. Implement `ToastPositionManager`
5. Implement `ToastQueue`
6. Tests unitarios
