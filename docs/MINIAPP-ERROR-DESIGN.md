# Design: MiniAppError

## Overview

The MiniAppError manages the error states for mini-apps. It provides error screens with messages, retry actions and errors reporte.

## Responsibilities

1. **Render** error states defined in YAML
2. **Show** error messages
3. **Manage** retry actions
4. **Report** errors to the server

## Architecture

```
MiniAppError
├── ErrorRenderer (error renderer)
├── ErrorState (error state)
├── ErrorActionManager (manager actions)
└── ErrorReporter (errors reporter)
```

## Error flow

```
1. MiniAppError.show(error)
   └── ErrorRenderer.show(error)
       └── Show error icon
       └── Show message
       └── Show retry action
       └── Report error
       └── Return ErrorView
   
2. MiniAppError.retry()
   └── ErrorActionManager.retry()
       └── Retry operation
       └── Return Boolean
   
3. MiniAppError.dismiss()
   └── ErrorState.dismiss()
       └── Ocultar error
       └── Clear state
```

## Components

### MiniAppError

```kotlin
class MiniAppError(
    private val renderer: ErrorRenderer,
    private val state: ErrorState,
    private val actionManager: ErrorActionManager,
    private val reporter: ErrorReporter
) {
    /**
     * Reveals an error.
     */
    @Composable
    fun Show(error: MiniAppErrorData) {
        renderer.Show(error)
    }
    
    /**
     * Retries the operation.
     */
    suspend fun retry(): Boolean {
        return actionManager.retry()
    }
    
    /**
     * Discards the error.
     */
    fun dismiss() {
        state.dismiss()
    }
    
    /**
     * Checks if there is an error.
     */
    fun hasError(): Boolean {
        return state.hasError()
    }
    
    /**
     * Returns the error current.
     */
    fun getError(): MiniAppErrorData? {
        return state.getError()
    }
}
```

### ErrorRenderer

```kotlin
class ErrorRenderer {
    
    @Composable
    fun Show(error: MiniAppErrorData) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = error.title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Message
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // retry Action
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { /* Retry */ }
            ) {
                Text("Retry")
            }
        }
    }
}
```

### ErrorState

```kotlin
class ErrorState {
    private var error: MiniAppErrorData? = null
    
    fun show(error: MiniAppErrorData) {
        this.error = error
    }
    
    fun dismiss() {
        error = null
    }
    
    fun hasError(): Boolean {
        return error != null
    }
    
    fun getError(): MiniAppErrorData? {
        return error
    }
}

data class MiniAppErrorData(
    val title: String,
    val message: String,
    val code: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)
```

### ErrorActionManager

```kotlin
class ErrorActionManager {
    private var retryAction: (suspend () -> Boolean)? = null
    
    fun setRetryAction(action: suspend () -> Boolean) {
        retryAction = action
    }
    
    suspend fun retry(): Boolean {
        return retryAction?.invoke() ?: false
    }
}
```

### ErrorReporter

```kotlin
class ErrorReporter(
    private val httpClient: HttpClient
) {
    suspend fun report(error: MiniAppErrorData) {
        try {
            httpClient.post(
                url = "$STORE_URL/errors",
                body = error
            )
        } catch (e: Exception) {
            // Handle reporte error
        }
    }
}
```

## UI integration

```kotlin
@Composable
fun ErrorScreen(
    viewModel: ErrorViewModel = koinViewModel()
) {
    val error by viewModel.error.collectAsState()
    
    error?.let {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Text(
                text = it.title,
                style = MaterialTheme.typography.titleMedium
            )
            
            Text(
                text = it.message,
                style = MaterialTheme.typography.bodyMedium
            )
            
            Button(
                onClick = { viewModel.retry() }
            ) {
                Text("Retry")
            }
        }
    }
}
```

## Error handling

```kotlin
sealed class ErrorException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ErrorException(message)
    class RetryFailed(message: String) : ErrorException(message)
    class ReportFailed(message: String) : ErrorException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Retry:** depends on the operation
- **Reporte:** < 1s

### Optimizations

1. **state cache** - state in memory
2. **asynchronous reporte** - do not block the UI
3. **efficient retry** - retry only operation fallida

## Security

1. **error validation** - error valid
2. **size limit** - message < 1KB
3. **HTML escape** - avoid XSS in messages

## Next steps

1. Implement `MiniAppError`
2. Implement `ErrorRenderer`
3. Implement `ErrorState`
4. Implement `ErrorActionManager`
5. Implement `ErrorReporter`
6. Tests unitarios
