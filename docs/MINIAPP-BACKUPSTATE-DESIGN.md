# Diseño: MiniAppBackupState

## Visión general

El MiniAppBackupState es el componente que gestiona los estados de backup de las mini-apps. Proporciona indicadores de backup con progreso y acciones.

## Responsabilidades

1. **Renderizar** estados de backup definidos en YAML
2. **Mostrar** progreso de backup
3. **Gestionar** creación de backup
4. **Notificar** cambios de backup

## Arquitectura

```
MiniAppBackupState
├── BackupStateRenderer (renderador de estados)
├── BackupState (estado de backup)
├── BackupManager (gestor de backup)
└── BackupStateNotifier (notificador de estados)
```

## Flujo de estado de backup

```
1. MiniAppBackupState.render(config)
   └── BackupStateRenderer.render(config)
       └── Mostrar indicador de backup
       └── Mostrar progreso
       └── Mostrar acción
       └── Retornar BackupStateView
   
2. MiniAppBackupState.backup()
   └── BackupManager.backup()
       └── Crear backup
       └── Retornar Boolean
```

## Componentes

### MiniAppBackupState

```kotlin
class MiniAppBackupState(
    private val renderer: BackupStateRenderer,
    private val state: BackupState,
    private val manager: BackupManager,
    private val notifier: BackupStateNotifier
) {
    /**
     * Renderiza un estado de backup.
     */
    @Composable
    fun Render(config: BackupStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Crea un backup.
     */
    suspend fun backup(): Boolean {
        return manager.backup()
    }
    
    /**
     * Obtiene el progreso de backup.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Establece el progreso de backup.
     */
    fun setProgress(progress: Float) {
        state.setProgress(progress)
        notifier.notifyChanged(progress)
    }
    
    /**
     * Verifica si el backup está completo.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class BackupStateConfig(
    val showProgress: Boolean = true,
    val showCancelButton: Boolean = true
)
```

### BackupStateRenderer

```kotlin
class BackupStateRenderer {
    
    @Composable
    fun Render(config: BackupStateConfig?) {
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
                imageVector = Icons.Default.Backup,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Creando backup...",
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

### BackupState

```kotlin
class BackupState {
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

### BackupManager

```kotlin
class BackupManager(
    private val context: Context
) {
    suspend fun backup(): Boolean {
        // Crear backup
        return true
    }
}
```

### BackupStateNotifier

```kotlin
class BackupStateNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notificar cambio de progreso
    }
}
```

## Integración con UI

```kotlin
@Composable
fun BackupStateScreen(
    viewModel: BackupStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppBackupState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class BackupStateException(message: String) : Exception(message) {
    class BackupFailed(message: String) : BackupStateException(message)
    class InvalidProgress(message: String) : BackupStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Backup:** Depende del tamaño
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Backup eficiente** — backup optimizado
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de progreso** — progreso entre 0 y 1
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppBackupState`
2. Implementar `BackupStateRenderer`
3. Implementar `BackupState`
4. Implementar `BackupManager`
5. Implementar `BackupStateNotifier`
6. Tests unitarios
