# Diseño: MiniAppLoading

## Visión general

El MiniAppLoading es el componente que gestiona los estados de carga de las mini-apps. Proporciona indicadores de carga con mensajes personalizables.

## Responsabilidades

1. **Renderizar** estados de carga definidos en YAML
2. **Mostrar** indicadores de carga
3. **Gestionar** tiempo de espera
4. **Manejar** errores de carga

## Arquitectura

```
MiniAppLoading
├── LoadingRenderer (renderizador de carga)
├── LoadingState (estado de carga)
├── TimeoutManager (gestor de tiempo de espera)
└── LoadingMessageProvider (proveedor de mensajes)
```

## Flujo de carga

```
1. MiniAppLoading.show(screen)
   └── LoadingRenderer.show(screen)
       └── Mostrar indicador de carga
       └── Mostrar mensaje
       └── Iniciar timeout
       └── Retornar LoadingView
   
2. MiniAppLoading.hide()
   └── LoadingState.hide()
       └── Ocultar indicador de carga
       └── Cancelar timeout
   
3. MiniAppLoading.timeout()
   └── TimeoutManager.timeout()
       └── Mostrar error de timeout
       └── Retornar Boolean
```

## Componentes

### MiniAppLoading

```kotlin
class MiniAppLoading(
    private val renderer: LoadingRenderer,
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

## Manejo de errores

```kotlin
sealed class LoadingException(message: String) : Exception(message) {
    class Timeout(message: String) : LoadingException(message)
    class RenderFailed(message: String) : LoadingException(message)
    class InvalidState(message: String) : LoadingException(message)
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

1. Implementar `MiniAppLoading`
2. Implementar `LoadingRenderer`
3. Implementar `LoadingState`
4. Implementar `TimeoutManager`
5. Implementar `LoadingMessageProvider`
6. Tests unitarios
