# Diseño: MiniAppRestoreFromArchiveState

## Visión general

El MiniAppRestoreFromArchiveState es el componente que gestiona los estados de restauración desde archivo de las mini-apps. Proporciona diálogos de restauración con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de restauración definidos en YAML
2. **Mostrar** confirmación de restauración
3. **Gestionar** acción de restauración
4. **Notificar** cambios de restauración

## Arquitectura

```
MiniAppRestoreFromArchiveState
├── RestoreFromArchiveStateRenderer (renderador de estados)
├── RestoreFromArchiveState (estado de restauración)
├── RestoreFromArchiveActionManager (gestor de acciones)
└── RestoreFromArchiveStateNotifier (notificador de estados)
```

## Flujo de estado de restauración

```
1. MiniAppRestoreFromArchiveState.render(config)
   └── RestoreFromArchiveStateRenderer.render(config)
       └── Mostrar confirmación
       └── Mostrar acción
       └── Retornar RestoreFromArchiveStateView
   
2. MiniAppRestoreFromArchiveState.restore(id)
   └── RestoreFromArchiveActionManager.restore(id)
       └── Restaurar contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppRestoreFromArchiveState

```kotlin
class MiniAppRestoreFromArchiveState(
    private val renderer: RestoreFromArchiveStateRenderer,
    private val state: RestoreFromArchiveState,
    private val actionManager: RestoreFromArchiveActionManager,
    private val notifier: RestoreFromArchiveStateNotifier
) {
    /**
     * Renderiza un estado de restauración.
     */
    @Composable
    fun Render(config: RestoreFromArchiveStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Restaura contenido.
     */
    suspend fun restore(id: String): Boolean {
        return actionManager.restore(id)
    }
    
    /**
     * Obtiene el contenido a restaurar.
     */
    fun getRestoreContent(): String? {
        return state.getRestoreContent()
    }
    
    /**
     * Establece el contenido a restaurar.
     */
    fun setRestoreContent(id: String) {
        state.setRestoreContent(id)
        notifier.notifyChanged(id)
    }
}

data class RestoreFromArchiveStateConfig(
    val showWarning: Boolean = true
)
```

### RestoreFromArchiveStateRenderer

```kotlin
class RestoreFromArchiveStateRenderer {
    
    @Composable
    fun Render(config: RestoreFromArchiveStateConfig?) {
        val showWarning = config?.showWarning ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.Unarchive,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Restaurar",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Advertencia
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "¿Estás seguro de que deseas restaurar este elemento? Volverá a estar disponible.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // Acciones
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { /* Cancelar */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
                
                Button(
                    onClick = { /* Restaurar */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Restaurar")
                }
            }
        }
    }
}
```

### RestoreFromArchiveState

```kotlin
class RestoreFromArchiveState {
    private var restoreContent: String? = null
    
    fun setRestoreContent(id: String) {
        restoreContent = id
    }
    
    fun getRestoreContent(): String? {
        return restoreContent
    }
}
```

### RestoreFromArchiveActionManager

```kotlin
class RestoreFromArchiveActionManager(
    private val httpClient: HttpClient
) {
    suspend fun restore(id: String): Boolean {
        // Restaurar contenido
        return true
    }
}
```

### RestoreFromArchiveStateNotifier

```kotlin
class RestoreFromArchiveStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun RestoreFromArchiveStateScreen(
    viewModel: RestoreFromArchiveStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppRestoreFromArchiveState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class RestoreFromArchiveStateException(message: String) : Exception(message) {
    class RestoreFailed(message: String) : RestoreFromArchiveStateException(message)
    class InvalidId(message: String) : RestoreFromArchiveStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **Restauración:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Restauración eficiente** — restauración optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de ID** — ID válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppRestoreFromArchiveState`
2. Implementar `RestoreFromArchiveStateRenderer`
3. Implementar `RestoreFromArchiveState`
4. Implementar `RestoreFromArchiveActionManager`
5. Implementar `RestoreFromArchiveStateNotifier`
6. Tests unitarios
