# Diseño: MiniAppArchiveState

## Visión general

El MiniAppArchiveState es el componente que gestiona los estados de archivo de las mini-apps. Proporciona diálogos de archivo con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de archivo definidos en YAML
2. **Mostrar** confirmación de archivo
3. **Gestionar** acción de archivo
4. **Notificar** cambios de archivo

## Arquitectura

```
MiniAppArchiveState
├── ArchiveStateRenderer (renderador de estados)
├── ArchiveState (estado de archivo)
├── ArchiveActionManager (gestor de acciones)
└── ArchiveStateNotifier (notificador de estados)
```

## Flujo de estado de archivo

```
1. MiniAppArchiveState.render(config)
   └── ArchiveStateRenderer.render(config)
       └── Mostrar confirmación
       └── Mostrar acción
       └── Retornar ArchiveStateView
   
2. MiniAppArchiveState.archive(id)
   └── ArchiveActionManager.archive(id)
       └── Archivar contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppArchiveState

```kotlin
class MiniAppArchiveState(
    private val renderer: ArchiveStateRenderer,
    private val state: ArchiveState,
    private val actionManager: ArchiveActionManager,
    private val notifier: ArchiveStateNotifier
) {
    /**
     * Renderiza un estado de archivo.
     */
    @Composable
    fun Render(config: ArchiveStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Archiva contenido.
     */
    suspend fun archive(id: String): Boolean {
        return actionManager.archive(id)
    }
    
    /**
     * Obtiene el contenido a archivar.
     */
    fun getArchiveContent(): String? {
        return state.getArchiveContent()
    }
    
    /**
     * Establece el contenido a archivar.
     */
    fun setArchiveContent(id: String) {
        state.setArchiveContent(id)
        notifier.notifyChanged(id)
    }
}

data class ArchiveStateConfig(
    val showWarning: Boolean = true
)
```

### ArchiveStateRenderer

```kotlin
class ArchiveStateRenderer {
    
    @Composable
    fun Render(config: ArchiveStateConfig?) {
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
                imageVector = Icons.Default.Archive,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Archivar",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Advertencia
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "¿Estás seguro de que deseas archivar este elemento? No estará disponible hasta que lo restaures.",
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
                    onClick = { /* Archivar */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Archivar")
                }
            }
        }
    }
}
```

### ArchiveState

```kotlin
class ArchiveState {
    private var archiveContent: String? = null
    
    fun setArchiveContent(id: String) {
        archiveContent = id
    }
    
    fun getArchiveContent(): String? {
        return archiveContent
    }
}
```

### ArchiveActionManager

```kotlin
class ArchiveActionManager(
    private val httpClient: HttpClient
) {
    suspend fun archive(id: String): Boolean {
        // Archivar contenido
        return true
    }
}
```

### ArchiveStateNotifier

```kotlin
class ArchiveStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ArchiveStateScreen(
    viewModel: ArchiveStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppArchiveState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class ArchiveStateException(message: String) : Exception(message) {
    class ArchiveFailed(message: String) : ArchiveStateException(message)
    class InvalidId(message: String) : ArchiveStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **Archivado:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Archivado eficiente** — archivado optimizado
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de ID** — ID válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppArchiveState`
2. Implementar `ArchiveStateRenderer`
3. Implementar `ArchiveState`
4. Implementar `ArchiveActionManager`
5. Implementar `ArchiveStateNotifier`
6. Tests unitarios
