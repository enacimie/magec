# Design: MiniAppNetworkState

## Overview

The MiniAppNetworkState manages the network states for mini-apps. It provides network indicators with connection type and speed.

## Responsibilities

1. **Render** network states defined in YAML
2. **Show** network indicators
3. **Manage** connection type
4. **Notify** network changes

## Architecture

```
MiniAppNetworkState
├── NetworkStateRenderer (state renderer)
├── NetworkState (network state)
├── NetworkTypeDetector (type network detector)
└── NetworkStateNotifier (state notifier)
```

## Flow network state

```
1. MiniAppNetworkState.render(config)
   └── NetworkStateRenderer.render(config)
       └── Show network indicator
       └── Show connection type
       └── Show speed
       └── Return NetworkStateView
   
2. MiniAppNetworkState.checkNetwork()
   └── NetworkTypeDetector.check()
       └── Detectar network type
       └── Return NetworkType
```

## Components

### MiniAppNetworkState

```kotlin
class MiniAppNetworkState(
    private val renderer: NetworkStateRenderer,
    private val state: NetworkState,
    private val typeDetector: NetworkTypeDetector,
    private val notifier: NetworkStateNotifier
) {
    /**
     * Renders a network state.
     */
    @Composable
    fun Render(config: NetworkStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Checks the network.
     */
    fun checkNetwork(): NetworkType {
        return typeDetector.check()
    }
    
    /**
     * Returns the network type.
     */
    fun getNetworkType(): NetworkType {
        return state.getNetworkType()
    }
    
    /**
     * Sets the network type.
     */
    fun setNetworkType(type: NetworkType) {
        state.setNetworkType(type)
        notifier.notifyChanged(type)
    }
    
    /**
     * Checks if there is connection.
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
            // network Indicator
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
            
            // network Type
            if (showNetworkType) {
                Text(
                    text = "Type: Wi-Fi",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            // Signal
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
                // Detectar celular type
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
        // Notify network change
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class NetworkStateException(message: String) : Exception(message) {
    class DetectionFailed(message: String) : NetworkStateException(message)
    class InvalidType(message: String) : NetworkStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Detection:** < 100ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient detection** - detection optimized
3. **efficient notification** - notification optimized

## Security

1. **type validation** - type valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppNetworkState`
2. Implement `NetworkStateRenderer`
3. Implement `NetworkState`
4. Implement `NetworkTypeDetector`
5. Implement `NetworkStateNotifier`
6. Tests unitarios
