# Design: MiniAppRateLimitState

## Overview

The MiniAppRateLimitState manages the limit rate states for mini-apps. It provides limit indicators with wait time and actions.

## Responsibilities

1. **Render** limit rate states defined in YAML
2. **Show** wait time
3. **Manage** requests retry
4. **Notify** limit changes

## Architecture

```
MiniAppRateLimitState
├── RateLimitStateRenderer (state renderer)
├── RateLimitState (limit state)
├── RateLimitManager (limit manager)
└── RateLimitStateNotifier (state notifier)
```

## Flow limit rate state

```
1. MiniAppRateLimitState.render(config)
   └── RateLimitStateRenderer.render(config)
       └── Show limit indicator
       └── Show wait time
       └── Show action
       └── Return RateLimitStateView
   
2. MiniAppRateLimitState.retry()
   └── RateLimitManager.retry()
       └── Retry request
       └── Return Boolean
```

## Components

### MiniAppRateLimitState

```kotlin
class MiniAppRateLimitState(
    private val renderer: RateLimitStateRenderer,
    private val state: RateLimitState,
    private val manager: RateLimitManager,
    private val notifier: RateLimitStateNotifier
) {
    /**
     * Renders a limit rate state.
     */
    @Composable
    fun Render(config: RateLimitStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Retries the request.
     */
    suspend fun retry(): Boolean {
        return manager.retry()
    }
    
    /**
     * Returns the wait time.
     */
    fun getRetryAfter(): Long {
        return state.getRetryAfter()
    }
    
    /**
     * Sets the wait time.
     */
    fun setRetryAfter(seconds: Long) {
        state.setRetryAfter(seconds)
        notifier.notifyChanged(seconds)
    }
    
    /**
     * Checks if it can retry.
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
            // Icon
            Icon(
                imageVector = Icons.Default.Speed,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Request limit reached",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Message
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "You have reached the request limit. Try again in a few moments.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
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
        // Retry request
        return true
    }
}
```

### RateLimitStateNotifier

```kotlin
class RateLimitStateNotifier {
    
    fun notifyChanged(retryAfter: Long) {
        // Notify limit change
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class RateLimitStateException(message: String) : Exception(message) {
    class RetryFailed(message: String) : RateLimitStateException(message)
    class InvalidRetryAfter(message: String) : RateLimitStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Retry:** server Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient retry** - retry optimized
3. **efficient notification** - notification optimized

## Security

1. **time validation** - time valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppRateLimitState`
2. Implement `RateLimitStateRenderer`
3. Implement `RateLimitState`
4. Implement `RateLimitManager`
5. Implement `RateLimitStateNotifier`
6. Tests unitarios
