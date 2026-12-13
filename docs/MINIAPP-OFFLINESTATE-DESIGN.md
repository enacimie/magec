# Design: MiniAppOfflineState

## Overview

The MiniAppOfflineState manages the states offline for mini-apps. It provides connection indicators and options for trabajar offline.

## Responsibilities

1. **Render** states offline defined in YAML
2. **Show** connection indicators
3. **Manage** mode offline
4. **Notify** connection changes

## Architecture

```
MiniAppOfflineState
├── OfflineStateRenderer (state renderer)
├── OfflineState (connection state)
├── ConnectivityManager (connection manager)
└── OfflineStateNotifier (state notifier)
```

## Flow state offline

```
1. MiniAppOfflineState.render(config)
   └── OfflineStateRenderer.render(config)
       └── Show connection indicator
       └── Show message
       └── Show action
       └── Return OfflineStateView
   
2. MiniAppOfflineState.checkConnection()
   └── ConnectivityManager.check()
       └── Check connection
       └── Return Boolean
   
3. MiniAppOfflineState.retry()
   └── ConnectivityManager.retry()
       └── Retry connection
       └── Return Boolean
```

## Components

### MiniAppOfflineState

```kotlin
class MiniAppOfflineState(
    private val renderer: OfflineStateRenderer,
    private val state: OfflineState,
    private val connectivityManager: ConnectivityManager,
    private val notifier: OfflineStateNotifier
) {
    /**
     * Renders a state offline.
     */
    @Composable
    fun Render(config: OfflineStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Checks the connection.
     */
    fun checkConnection(): Boolean {
        return connectivityManager.check()
    }
    
    /**
     * Retries the connection.
     */
    suspend fun retry(): Boolean {
        return connectivityManager.retry()
    }
    
    /**
     * Checks if is conectado.
     */
    fun isConnected(): Boolean {
        return state.isConnected()
    }
    
    /**
     * Sets the connection state.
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
            // Icon
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Message
            if (showOfflineMessage) {
                Text(
                    text = offlineMessage,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
            
            // retry Action
            if (showRetryButton) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* Retry */ }
                ) {
                    Text("Retry")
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
        // Retry connection
        return check()
    }
}
```

### OfflineStateNotifier

```kotlin
class OfflineStateNotifier {
    
    fun notifyChanged(connected: Boolean) {
        // Notify connection change
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class OfflineStateException(message: String) : Exception(message) {
    class ConnectionFailed(message: String) : OfflineStateException(message)
    class RetryFailed(message: String) : OfflineStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Verification:** < 100ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient verification** - verification optimized
3. **efficient notification** - notification optimized

## Security

1. **connection validation** - connection valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppOfflineState`
2. Implement `OfflineStateRenderer`
3. Implement `OfflineState`
4. Implement `ConnectivityManager`
5. Implement `OfflineStateNotifier`
6. Tests unitarios
