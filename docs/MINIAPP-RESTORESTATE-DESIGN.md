# Diseño: MiniAppRestoreState

## Visión general

El MiniAppRestoreState es el componente que gestiona los estados de restauración de las mini-apps. Proporciona indicadores de restauración con progreso y acciones.

## Responsabilidades

1. **Renderizar** estados de restauración definidos en YAML
2. **Mostrar** progreso de restauración
3. **Gestionar** restauración de datos
4. **Notificar** cambios de restauración

## Arquitectura

```
MiniAppRestoreState
├── RestoreStateRenderer (renderador de estados)
├── RestoreState (estado de restauración)
├── RestoreManager (gestor de restauración)
└── RestoreStateNotifier (notificador de estados)
```

## Flujo de estado de restauración

```
1. MiniAppRestoreState.render(config)
   └── RestoreStateRenderer.render(config)
       └── Mostrar indicador de restauración
       └── Mostrar progreso
       └── Mostrar acción
       └── Retornar RestoreStateView
   
2. MiniAppRestoreState.restore()
   └── RestoreManager.restore()
       └── Restaurar datos
       └── Retornar Boolean
```

## Componentes

### MiniAppRestoreState

```kotlin
class MiniAppRestoreState(
    private val renderer: RestoreStateRenderer,
    private val state: RestoreState,
    private val manager: RestoreManager,
    private val notifier: RestoreStateNotifier
) {
    /**
     * Renderiza un estado de restauración.
     */
    @Composable
    fun Render(config: RestoreStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Restaura los datos.
     */
    suspend fun restore(): Boolean {
        return manager.restore()
    }
    
    /**
     * Obtiene el progreso de restauración.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Establece el progreso de restauración.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Verifica si la restauración está completa.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class RestoreStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
)
```

### RestoreStateRenderer

```kotlin
class RestoreStateRenderer {
    
    @Composable
    fun Render(config: RestoreStateConfig?) {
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
                imageVector = Icons.Default.Restore,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Restaurando...",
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

### RestoreState

```kotlin
class RestoreState {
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

### RestoreManager

```kotlin
class RestoreManager(
    private val context: Context
) {
    suspend fun restore(): Boolean {
        // Restaurar datos
        return true
    }
}
```

### RestoreStateNotifier

```kotlin
class RestoreStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notificar cambio de progreso
    }
}
```

## Integración con UI

```kotlin
@Composable
fun RestoreStateScreen(
    viewModel: RestoreStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppRestoreState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class RestoreStateException(message: String) : Exception(message) {
    class RestoreFailed(message: String) : RestoreStateException(message)
    class InvalidProgress(message: String) : RestoreStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Restauración:** Depende del tamaño
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Restauración eficiente** — restauración optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de progreso** — progreso entre 0 y 1
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppRestoreState`
2. Implementar `RestoreStateRenderer`
3. Implementar `RestoreState`
4. Implementar `RestoreManager`
5. Implementar `RestoreStateNotifier`
6. Tests unitarios
