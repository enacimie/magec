# Diseño: MiniAppRateLimitState

## Visión general

El MiniAppRateLimitState es el componente que gestiona los estados de límite de tasa de las mini-apps. Proporciona indicadores de límite con tiempo de espera y acciones.

## Responsabilidades

1. **Renderizar** estados de límite de tasa definidos en YAML
2. **Mostrar** tiempo de espera
3. **Gestionar** reintento de peticiones
4. **Notificar** cambios de límite

## Arquitectura

```
MiniAppRateLimitState
├── RateLimitStateRenderer (renderador de estados)
├── RateLimitState (estado de límite)
├── RateLimitManager (gestor de límites)
└── RateLimitStateNotifier (notificador de estados)
```

## Flujo de estado de límite de tasa

```
1. MiniAppRateLimitState.render(config)
   └── RateLimitStateRenderer.render(config)
       └── Mostrar indicador de límite
       └── Mostrar tiempo de espera
       └── Mostrar acción
       └── Retornar RateLimitStateView
   
2. MiniAppRateLimitState.retry()
   └── RateLimitManager.retry()
       └── Reintentar petición
       └── Retornar Boolean
```

## Componentes

### MiniAppRateLimitState

```kotlin
class MiniAppRateLimitState(
    private val renderer: RateLimitStateRenderer,
    private val state: RateLimitState,
    private val manager: RateLimitManager,
    private val notifier: RateLimitStateNotifier
) {
    /**
     * Renderiza un estado de límite de tasa.
     */
    @Composable
    fun Render(config: RateLimitStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Reintenta la petición.
     */
    suspend fun retry(): Boolean {
        return manager.retry()
    }
    
    /**
     * Obtiene el tiempo de espera.
     */
    fun getRetryAfter(): Long {
        return state.getRetryAfter()
    }
    
    /**
     * Establece el tiempo de espera.
     */
    fun setRetryAfter(seconds: Long) {
        state.setRetryAfter(seconds)
        notifier.notifyChanged(seconds)
    }
    
    /**
     * Verifica si puede reintentar.
     */
    fun canRetry(): Boolean {
        return state.canRetry()
    }
}

data class RateLimitStateConfig(
    val showRetryButton: Boolean = true
}
```

### RateLimitStateRenderer

```kotlin
class RateLimitStateRenderer {
    
    @Composable
    fun Render(config: RateLimitStateConfig?) {
        val showRetryButton = config?.showRetryButton ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.Speed,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Límite de peticiones alcanzado",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Mensaje
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Has alcanzado el límite de peticiones. Intenta de nuevo en unos momentos.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Acción de reintento
            if (showRetryButton) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* Reintentar */ }
                ) {
                    Text("Reintentar")
                }
            }
        }
    }
}
```

### RateLimitState

```kotlin
class RateLimitState {
    private var retryAfter: Long = 0
    
    fun setRetryAfter(seconds: Long) {
        retryAfter = seconds
    }
    
    fun getRetryAfter(): Long {
        return retryAfter
    }
    
    fun canRetry(): Boolean {
        return retryAfter <= 0
    }
}
```

### RateLimitManager

```kotlin
class RateLimitManager {
    suspend fun retry(): Boolean {
        // Reintentar petición
        return true
    }
}
```

### RateLimitStateNotifier

```kotlin
class RateLimitStateNotifier {
    
    fun notifyChanged(retryAfter: Long) {
        // Notificar cambio de límite
    }
}
```

## Integración con UI

```kotlin
@Composable
fun RateLimitStateScreen(
    viewModel: RateLimitStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val retryAfter by viewModel.retryAfter.collectAsState()
    
    MiniAppRateLimitState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class RateLimitStateException(message: String) : Exception(message) {
    class RetryFailed(message: String) : RateLimitStateException(message)
    class InvalidRetryAfter(message: String) : RateLimitStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Reintento:** Depende del servidor
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Reintento eficiente** — reintento optimizado
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de tiempo** — tiempo válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppRateLimitState`
2. Implementar `RateLimitStateRenderer`
3. Implementar `RateLimitState`
4. Implementar `RateLimitManager`
5. Implementar `RateLimitStateNotifier`
6. Tests unitarios
