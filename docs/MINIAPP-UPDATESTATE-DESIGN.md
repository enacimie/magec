# Diseño: MiniAppUpdateState

## Visión general

El MiniAppUpdateState es el componente que gestiona los estados de actualización de las mini-apps. Proporciona indicadores de actualización con progreso y acciones.

## Responsabilidades

1. **Renderizar** estados de actualización definidos en YAML
2. **Mostrar** progreso de actualización
3. **Gestionar** descarga de actualización
4. **Notificar** cambios de actualización

## Arquitectura

```
MiniAppUpdateState
├── UpdateStateRenderer (renderador de estados)
├── UpdateState (estado de actualización)
├── UpdateDownloader (descargador de actualizaciones)
└── UpdateStateNotifier (notificador de estados)
```

## Flujo de estado de actualización

```
1. MiniAppUpdateState.render(config)
   └── UpdateStateRenderer.render(config)
       └── Mostrar indicador de actualización
       └── Mostrar progreso
       └── Mostrar acción
       └── Retornar UpdateStateView
   
2. MiniAppUpdateState.download()
   └── UpdateDownloader.download()
       └── Descargar actualización
       └── Retornar Boolean
```

## Componentes

### MiniAppUpdateState

```kotlin
class MiniAppUpdateState(
    private val renderer: UpdateStateRenderer,
    private val state: UpdateState,
    private val downloader: UpdateDownloader,
    private val notifier: UpdateStateNotifier
) {
    /**
     * Renderiza un estado de actualización.
     */
    @Composable
    fun Render(config: UpdateStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Descarga la actualización.
     */
    suspend fun download(): Boolean {
        return downloader.download()
    }
    
    /**
     * Obtiene el progreso de actualización.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Establece el progreso de actualización.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Verifica si la actualización está completa.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class UpdateStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
}
```

### UpdateStateRenderer

```kotlin
class UpdateStateRenderer {
    
    @Composable
    fun Render(config: UpdateStateConfig?) {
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
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Actualización disponible",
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

### UpdateState

```kotlin
class UpdateState {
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

### UpdateDownloader

```kotlin
class UpdateDownloader(
    private val httpClient: HttpClient
) {
    suspend fun download(): Boolean {
        // Descargar actualización
        return true
    }
}
```

### UpdateStateNotifier

```kotlin
class UpdateStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notificar cambio de progreso
    }
}
```

## Integración con UI

```kotlin
@Composable
fun UpdateStateScreen(
    viewModel: UpdateStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppUpdateState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class UpdateStateException(message: String) : Exception(message) {
    class DownloadFailed(message: String) : UpdateStateException(message)
    class InvalidProgress(message: String) : UpdateStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Descarga:** Depende del tamaño
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Descarga eficiente** — descarga optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de progreso** — progreso entre 0 y 1
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppUpdateState`
2. Implementar `UpdateStateRenderer`
3. Implementar `UpdateState`
4. Implementar `UpdateDownloader`
5. Implementar `UpdateStateNotifier`
6. Tests unitarios
