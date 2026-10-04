# Diseño: MiniAppLoadingState

## Visión general

El MiniAppLoadingState es el componente que gestiona los estados de carga de las mini-apps. Proporciona indicadores de carga con mensajes personalizables.

## Responsabilidades

1. **Renderizar** estados de carga definidos en YAML
2. **Mostrar** indicadores de carga
3. **Gestionar** tiempo de espera
4. **Manejar** errores de carga

## Arquitectura

```
MiniAppLoadingState
├── LoadingStateRenderer (renderizador de carga)
├── LoadingState (estado de carga)
├── TimeoutManager (gestor de tiempo de espera)
└── LoadingMessageProvider (proveedor de mensajes)
```

## Flujo de carga

```
1. MiniAppLoadingState.show(screen)
   └── LoadingStateRenderer.show(screen)
       └── Mostrar indicador de carga
       └── Mostrar mensaje
       └── Iniciar timeout
       └── Retornar LoadingStateView
   
2. MiniAppLoadingState.hide()
   └── LoadingState.hide()
       └── Ocultar indicador de carga
       └── Cancelar timeout
   
3. MiniAppLoadingState.timeout()
   └── TimeoutManager.timeout()
       └── Mostrar error de timeout
       └── Retornar Boolean
```

## Componentes

### MiniAppLoadingState

```kotlin
class MiniAppLoadingState(
    private val renderer: LoadingStateRenderer,
    private val state: LoadingState,
    private val timeoutManager: TimeoutManager,
    private val messageProvider: LoadingMessageProvider
) {
    /**
     * Muestra un estado de carga.
     */
    @Composable
    fun Show(screen: Screen) {
        renderer.Show(screen)
    }
    
    /**
     * Oculta el estado de carga.
     */
    fun hide() {
        state.hide()
        timeoutManager.cancel()
    }
    
    /**
     * Verifica si está cargando.
     */
    fun isLoading(): Boolean {
        return state.isLoading()
    }
    
    /**
     * Obtiene el mensaje de carga.
     */
    fun getMessage(): String {
        return messageProvider.getMessage()
    }
}
```

### LoadingStateRenderer

```kotlin
class LoadingStateRenderer {
    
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
                    text = "Cargando...",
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
        return "Cargando..."
    }
}
```

## Integración con UI

```kotlin
@Composable
fun LoadingStateScreen(
    viewModel: LoadingStateViewModel = koinViewModel()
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

## Manejo de errores

```kotlin
sealed class LoadingStateException(message: String) : Exception(message) {
    class Timeout(message: String) : LoadingStateException(message)
    class RenderFailed(message: String) : LoadingStateException(message)
    class InvalidState(message: String) : LoadingStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Timeout:** 30s
- **Cancelación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Cancelación automática** — cancelar timeout al ocultar
3. **Renderizado eficiente** — solo renderizar si está cargando

## Seguridad

1. **Validación de timeout** — timeout válido
2. **Límite de tiempo** — máximo 5 minutos
3. **Cancelación** — cancelar al desmontar

## Próximos pasos

1. Implementar `MiniAppLoadingState`
2. Implementar `LoadingStateRenderer`
3. Implementar `LoadingState`
4. Implementar `TimeoutManager`
5. Implementar `LoadingMessageProvider`
6. Tests unitarios
