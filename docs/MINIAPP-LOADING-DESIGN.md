# Design: MiniAppLoading

## Overview

The MiniAppLoading manages the loading states for mini-apps. It provides loading indicators with messages customizable.

## Responsibilities

1. **Render** loading states defined in YAML
2. **Show** loading indicators
3. **Manage** wait time
4. **Handle** loads errors

## Architecture

```
MiniAppLoading
├── LoadingRenderer (load renderer)
├── LoadingState (loading state)
├── TimeoutManager (time wait manager)
└── LoadingMessageProvider (messages proveedor)
```

## Loading flow

```
1. MiniAppLoading.show(screen)
   └── LoadingRenderer.show(screen)
       └── Show loads indicator
       └── Show message
       └── Start timeout
       └── Return LoadingView
   
2. MiniAppLoading.hide()
   └── LoadingState.hide()
       └── Ocultar loads indicator
       └── Cancel timeout
   
3. MiniAppLoading.timeout()
   └── TimeoutManager.timeout()
       └── Show timeout error
       └── Return Boolean
```

## Components

### MiniAppLoading

```kotlin
class MiniAppLoading(
    private val renderer: LoadingRenderer,
    private val state: LoadingState,
    private val timeoutManager: TimeoutManager,
    private val messageProvider: LoadingMessageProvider
) {
    /**
     * Reveals a loading state.
     */
    @Composable
    fun Show(screen: Screen) {
        renderer.Show(screen)
    }
    
    /**
     * Oculta the loading state.
     */
    fun hide() {
        state.hide()
        timeoutManager.cancel()
    }
    
    /**
     * Checks if is loading.
     */
    fun isLoading(): Boolean {
        return state.isLoading()
    }
    
    /**
     * Returns the loads message.
     */
    fun getMessage(): String {
        return messageProvider.getMessage()
    }
}
```

### LoadingRenderer

```kotlin
class LoadingRenderer {
    
    @Composable
    fun Show(screen: Screen) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "Loading...",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
```

### LoadingState

```kotlin
class LoadingState {
    private var isLoading = false
    private var message: String? = null
    
    fun show(message: String? = null) {
        isLoading = true
        this.message = message
    }
    
    fun hide() {
        isLoading = false
        message = null
    }
    
    fun isLoading(): Boolean {
        return isLoading
    }
    
    fun getMessage(): String? {
        return message
    }
}
```

### TimeoutManager

```kotlin
class TimeoutManager(
    private val timeoutMs: Long = 30000
) {
    private var job: Job? = null
    
    fun start(onTimeout: () -> Unit) {
        job = CoroutineScope(Dispatchers.Main).launch {
            delay(timeoutMs)
            onTimeout()
        }
    }
    
    fun cancel() {
        job?.cancel()
    }
}
```

### LoadingMessageProvider

```kotlin
class LoadingMessageProvider {
    
    fun getMessage(): String {
        return "Loading..."
    }
}
```

## UI integration

```kotlin
@Composable
fun LoadingScreen(
    viewModel: LoadingViewModel = koinViewModel()
) {
    val isLoading by viewModel.isLoading.collectAsState()
    
    if (isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}
```

## Error handling

```kotlin
sealed class LoadingException(message: String) : Exception(message) {
    class Timeout(message: String) : LoadingException(message)
    class RenderFailed(message: String) : LoadingException(message)
    class InvalidState(message: String) : LoadingException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Timeout:** 30s
- **Cancellation:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **automatic cancellation** - cancel timeout on the ocultar
3. **efficient rendering** - only render if is loading

## Security

1. **timeout validation** - timeout valid
2. **time limit** - maximum 5 minutos
3. **Cancellation** - cancel on the desmontar

## Next steps

1. Implement `MiniAppLoading`
2. Implement `LoadingRenderer`
3. Implement `LoadingState`
4. Implement `TimeoutManager`
5. Implement `LoadingMessageProvider`
6. Tests unitarios
