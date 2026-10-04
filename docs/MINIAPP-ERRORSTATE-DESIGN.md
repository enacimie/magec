# Diseño: MiniAppErrorState

## Visión general

El MiniAppErrorState es el componente que gestiona los estados de error de las mini-apps. Proporciona pantallas de error con mensajes, acciones de reintento y reporte de errores.

## Responsabilidades

1. **Renderizar** estados de error definidos en YAML
2. **Mostrar** mensajes de error
3. **Gestionar** acciones de reintento
4. **Reportar** errores al servidor

## Arquitectura

```
MiniAppErrorState
├── ErrorStateRenderer (renderador de errores)
├── ErrorState (estado de error)
├── ErrorActionManager (gestor de acciones)
└── ErrorReporter (reportador de errores)
```

## Flujo de error

```
1. MiniAppErrorState.show(error)
   └── ErrorStateRenderer.show(error)
       └── Mostrar icono de error
       └── Mostrar mensaje
       └── Mostrar acción de reintento
       └── Reportar error
       └── Retornar ErrorStateView
   
2. MiniAppErrorState.retry()
   └── ErrorActionManager.retry()
       └── Reintentar operación
       └── Retornar Boolean
```

## Componentes

### MiniAppErrorState

```kotlin
class MiniAppErrorState(
    private val renderer: ErrorStateRenderer,
    private val state: ErrorState,
    private val actionManager: ErrorActionManager,
    private val reporter: ErrorReporter
) {
    /**
     * Muestra un error.
     */
    @Composable
    fun Show(error: MiniAppErrorData) {
        renderer.Show(error)
    }
    
    /**
     * Reintenta la operación.
     */
    suspend fun retry(): Boolean {
        return actionManager.retry()
    }
    
    /**
     * Descarta el error.
     */
    fun dismiss() {
        state.dismiss()
    }
    
    /**
     * Verifica si hay un error.
     */
    fun hasError(): Boolean {
        return state.hasError()
    }
    
    /**
     * Obtiene el error actual.
     */
    fun getError(): MiniAppErrorData? {
        return state.getError()
    }
}
```

### ErrorStateRenderer

```kotlin
class ErrorStateRenderer {
    
    @Composable
    fun Show(error: MiniAppErrorData) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = error.title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Mensaje
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Acción de reintento
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { /* Reintentar */ }
            ) {
                Text("Reintentar")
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
            // Manejar error de reporte
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ErrorStateScreen(
    viewModel: ErrorStateViewModel = koinViewModel()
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
                Text("Reintentar")
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ErrorStateException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ErrorStateException(message)
    class RetryFailed(message: String) : ErrorStateException(message)
    class ReportFailed(message: String) : ErrorStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Reintento:** Depende de la operación
- **Reporte:** < 1s

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Reporte asíncrono** — no bloquear UI
3. **Reintento eficiente** — reintentar solo operación fallida

## Seguridad

1. **Validación de error** — error válido
2. **Límite de tamaño** — mensaje < 1KB
3. **Escape de HTML** — evitar XSS en mensajes

## Próximos pasos

1. Implementar `MiniAppErrorState`
2. Implementar `ErrorStateRenderer`
3. Implementar `ErrorState`
4. Implementar `ErrorActionManager`
5. Implementar `ErrorReporter`
6. Tests unitarios
