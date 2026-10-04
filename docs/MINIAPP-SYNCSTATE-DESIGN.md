# Diseño: MiniAppSyncState

## Visión general

El MiniAppSyncState es el componente que gestiona los estados de sincronización de las mini-apps. Proporciona indicadores de sincronización con progreso y acciones.

## Responsabilidades

1. **Renderizar** estados de sincronización definidos en YAML
2. **Mostrar** progreso de sincronización
3. **Gestionar** sincronización de datos
4. **Notificar** cambios de sincronización

## Arquitectura

```
MiniAppSyncState
├── SyncStateRenderer (renderador de estados)
├── SyncState (estado de sincronización)
├── SyncManager (gestor de sincronización)
└── SyncStateNotifier (notificador de estados)
```

## Flujo de estado de sincronización

```
1. MiniAppSyncState.render(config)
   └── SyncStateRenderer.render(config)
       └── Mostrar indicador de sincronización
       └── Mostrar progreso
       └── Mostrar acción
       └── Retornar SyncStateView
   
2. MiniAppSyncState.sync()
   └── SyncManager.sync()
       └── Sincronizar datos
       └── Retornar Boolean
```

## Componentes

### MiniAppSyncState

```kotlin
class MiniAppSyncState(
    private val renderer: SyncStateRenderer,
    private val state: SyncState,
    private val manager: SyncManager,
    private val notifier: SyncStateNotifier
) {
    /**
     * Renderiza un estado de sincronización.
     */
    @Composable
    fun Render(config: SyncStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Sincroniza los datos.
     */
    suspend fun sync(): Boolean {
        return manager.sync()
    }
    
    /**
     * Obtiene el progreso de sincronización.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Establece el progreso de sincronización.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Verifica si la sincronización está completa.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class SyncStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
)
```

### SyncStateRenderer

```kotlin
class SyncStateRenderer {
    
    @Composable
    fun Render(config: SyncStateConfig?) {
        val showProgress = config?.showProgress ?: true
        val showCancelButton = config?.showCancelButton ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Sincronizando...",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Progreso
            if (showProgress) {
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { 0.5f },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "50%",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            // Acción de cancelar
            if (showCancelButton) {
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    onClick = { /* Cancelar */ }
                ) {
                    Text("Cancelar")
                }
            }
        }
    }
}
```

### SyncState

```kotlin
class SyncState {
    private var progress: Float = 0f
    
    fun setProgress(progress: Float) {
        this.progress = progress.coerceIn(0f, 1f)
    }
    
    fun getProgress(): Float {
        return progress
    }
    
    fun isComplete(): Boolean {
        return progress >= 1f
    }
}
```

### SyncManager

```kotlin
class SyncManager(
    private val httpClient: HttpClient
) {
    suspend fun sync(): Boolean {
        // Sincronizar datos
        return true
    }
}
```

### SyncStateNotifier

```kotlin
class SyncStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notificar cambio de progreso
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SyncStateScreen(
    viewModel: SyncStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppSyncState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class SyncStateException(message: String) : Exception(message) {
    class SyncFailed(message: String) : SyncStateException(message)
    class InvalidProgress(message: String) : SyncStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Sincronización:** Depende de los datos
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Sincronización eficiente** — sincronización optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de progreso** — progreso entre 0 y 1
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppSyncState`
2. Implementar `SyncStateRenderer`
3. Implementar `SyncState`
4. Implementar `SyncManager`
5. Implementar `SyncStateNotifier`
6. Tests unitarios
