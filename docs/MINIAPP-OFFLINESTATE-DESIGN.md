# Diseño: MiniAppOfflineState

## Visión general

El MiniAppOfflineState es el componente que gestiona los estados sin conexión de las mini-apps. Proporciona indicadores de conexión y opciones para trabajar sin conexión.

## Responsabilidades

1. **Renderizar** estados sin conexión definidos en YAML
2. **Mostrar** indicadores de conexión
3. **Gestionar** modo sin conexión
4. **Notificar** cambios de conexión

## Arquitectura

```
MiniAppOfflineState
├── OfflineStateRenderer (renderador de estados)
├── OfflineState (estado de conexión)
├── ConnectivityManager (gestor de conexión)
└── OfflineStateNotifier (notificador de estados)
```

## Flujo de estado sin conexión

```
1. MiniAppOfflineState.render(config)
   └── OfflineStateRenderer.render(config)
       └── Mostrar indicador de conexión
       └── Mostrar mensaje
       └── Mostrar acción
       └── Retornar OfflineStateView
   
2. MiniAppOfflineState.checkConnection()
   └── ConnectivityManager.check()
       └── Verificar conexión
       └── Retornar Boolean
   
3. MiniAppOfflineState.retry()
   └── ConnectivityManager.retry()
       └── Reintentar conexión
       └── Retornar Boolean
```

## Componentes

### MiniAppOfflineState

```kotlin
class MiniAppOfflineState(
    private val renderer: OfflineStateRenderer,
    private val state: OfflineState,
    private val connectivityManager: ConnectivityManager,
    private val notifier: OfflineStateNotifier
) {
    /**
     * Renderiza un estado sin conexión.
     */
    @Composable
    fun Render(config: OfflineStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Verifica la conexión.
     */
    fun checkConnection(): Boolean {
        return connectivityManager.check()
    }
    
    /**
     * Reintenta la conexión.
     */
    suspend fun retry(): Boolean {
        return connectivityManager.retry()
    }
    
    /**
     * Verifica si está conectado.
     */
    fun isConnected(): Boolean {
        return state.isConnected()
    }
    
    /**
     * Establece el estado de conexión.
     */
    fun setConnected(connected: Boolean) {
        state.setConnected(connected)
        notifier.notifyChanged(connected)
    }
}

data class OfflineStateConfig(
    val showRetryButton: Boolean = true,
    val showOfflineMessage: Boolean = true,
    val offlineMessage: String = "No internet connection"
}
```

### OfflineStateRenderer

```kotlin
class OfflineStateRenderer {
    
    @Composable
    fun Render(config: OfflineStateConfig?) {
        val showRetryButton = config?.showRetryButton ?: true
        val showOfflineMessage = config?.showOfflineMessage ?: true
        val offlineMessage = config?.offlineMessage ?: "No internet connection"
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Mensaje
            if (showOfflineMessage) {
                Text(
                    text = offlineMessage,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
            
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

### OfflineState

```kotlin
class OfflineState {
    private var isConnected = true
    
    fun setConnected(connected: Boolean) {
        isConnected = connected
    }
    
    fun isConnected(): Boolean {
        return isConnected
    }
}
```

### ConnectivityManager

```kotlin
class ConnectivityManager(
    private val context: Context
) {
    fun check(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
    
    suspend fun retry(): Boolean {
        // Reintentar conexión
        return check()
    }
}
```

### OfflineStateNotifier

```kotlin
class OfflineStateNotifier {
    
    fun notifyChanged(connected: Boolean) {
        // Notificar cambio de conexión
    }
}
```

## Integración con UI

```kotlin
@Composable
fun OfflineStateScreen(
    viewModel: OfflineStateViewModel = koinViewModel()
) {
    val isConnected by viewModel.isConnected.collectAsState()
    val config by viewModel.config.collectAsState()
    
    if (!isConnected) {
        MiniAppOfflineState.Render(config)
    }
}
```

## Manejo de errores

```kotlin
sealed class OfflineStateException(message: String) : Exception(message) {
    class ConnectionFailed(message: String) : OfflineStateException(message)
    class RetryFailed(message: String) : OfflineStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Verificación:** < 100ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Verificación eficiente** — verificación optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de conexión** — conexión válida
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppOfflineState`
2. Implementar `OfflineStateRenderer`
3. Implementar `OfflineState`
4. Implementar `ConnectivityManager`
5. Implementar `OfflineStateNotifier`
6. Tests unitarios
