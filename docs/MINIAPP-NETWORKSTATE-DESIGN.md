# Diseño: MiniAppNetworkState

## Visión general

El MiniAppNetworkState es el componente que gestiona los estados de red de las mini-apps. Proporciona indicadores de red con tipo de conexión y velocidad.

## Responsabilidades

1. **Renderizar** estados de red definidos en YAML
2. **Mostrar** indicadores de red
3. **Gestionar** tipo de conexión
4. **Notificar** cambios de red

## Arquitectura

```
MiniAppNetworkState
├── NetworkStateRenderer (renderador de estados)
├── NetworkState (estado de red)
├── NetworkTypeDetector (detector de tipo de red)
└── NetworkStateNotifier (notificador de estados)
```

## Flujo de estado de red

```
1. MiniAppNetworkState.render(config)
   └── NetworkStateRenderer.render(config)
       └── Mostrar indicador de red
       └── Mostrar tipo de conexión
       └── Mostrar velocidad
       └── Retornar NetworkStateView
   
2. MiniAppNetworkState.checkNetwork()
   └── NetworkTypeDetector.check()
       └── Detectar tipo de red
       └── Retornar NetworkType
```

## Componentes

### MiniAppNetworkState

```kotlin
class MiniAppNetworkState(
    private val renderer: NetworkStateRenderer,
    private val state: NetworkState,
    private val typeDetector: NetworkTypeDetector,
    private val notifier: NetworkStateNotifier
) {
    /**
     * Renderiza un estado de red.
     */
    @Composable
    fun Render(config: NetworkStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Verifica la red.
     */
    fun checkNetwork(): NetworkType {
        return typeDetector.check()
    }
    
    /**
     * Obtiene el tipo de red.
     */
    fun getNetworkType(): NetworkType {
        return state.getNetworkType()
    }
    
    /**
     * Establece el tipo de red.
     */
    fun setNetworkType(type: NetworkType) {
        state.setNetworkType(type)
        notifier.notifyChanged(type)
    }
    
    /**
     * Verifica si hay conexión.
     */
    fun isConnected(): Boolean {
        return state.isConnected()
    }
}

data class NetworkStateConfig(
    val showNetworkType: Boolean = true,
    val showSignalStrength: Boolean = true
)

enum class NetworkType {
    WIFI,
    CELLULAR_5G,
    CELLULAR_4G,
    CELLULAR_3G,
    CELLULAR_2G,
    NONE
}
```

### NetworkStateRenderer

```kotlin
class NetworkStateRenderer {
    
    @Composable
    fun Render(config: NetworkStateConfig?) {
        val showNetworkType = config?.showNetworkType ?: true
        val showSignalStrength = config?.showSignalStrength ?: true
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Indicador de red
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.NetworkWifi,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Text(
                    text = "Network Status",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Tipo de red
            if (showNetworkType) {
                Text(
                    text = "Type: Wi-Fi",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            // Señal
            if (showSignalStrength) {
                Text(
                    text = "Signal: Strong",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
```

### NetworkState

```kotlin
class NetworkState {
    private var networkType = NetworkType.NONE
    
    fun setNetworkType(type: NetworkType) {
        networkType = type
    }
    
    fun getNetworkType(): NetworkType {
        return networkType
    }
    
    fun isConnected(): Boolean {
        return networkType != NetworkType.NONE
    }
}
```

### NetworkTypeDetector

```kotlin
class NetworkTypeDetector(
    private val context: Context
) {
    fun check(): NetworkType {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return NetworkType.NONE
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return NetworkType.NONE
        
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                // Detectar tipo de celular
                NetworkType.CELLULAR_4G
            }
            else -> NetworkType.NONE
        }
    }
}
```

### NetworkStateNotifier

```kotlin
class NetworkStateNotifier {
    
    fun notifyChanged(type: NetworkType) {
        // Notificar cambio de red
    }
}
```

## Integración con UI

```kotlin
@Composable
fun NetworkStateScreen(
    viewModel: NetworkStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val networkType by viewModel.networkType.collectAsState()
    
    MiniAppNetworkState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class NetworkStateException(message: String) : Exception(message) {
    class DetectionFailed(message: String) : NetworkStateException(message)
    class InvalidType(message: String) : NetworkStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Detección:** < 100ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Detección eficiente** — detección optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de tipo** — tipo válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppNetworkState`
2. Implementar `NetworkStateRenderer`
3. Implementar `NetworkState`
4. Implementar `NetworkTypeDetector`
5. Implementar `NetworkStateNotifier`
6. Tests unitarios
