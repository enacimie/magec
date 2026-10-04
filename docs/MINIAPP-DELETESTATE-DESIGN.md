# Diseño: MiniAppDeleteState

## Visión general

El MiniAppDeleteState es el componente que gestiona los estados de eliminación de las mini-apps. Proporciona diálogos de confirmación con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de eliminación definidos en YAML
2. **Mostrar** confirmación de eliminación
3. **Gestionar** acción de eliminación
4. **Notificar** cambios de eliminación

## Arquitectura

```
MiniAppDeleteState
├── DeleteStateRenderer (renderador de estados)
├── DeleteState (estado de eliminación)
├── DeleteActionManager (gestor de acciones)
└── DeleteStateNotifier (notificador de estados)
```

## Flujo de estado de eliminación

```
1. MiniAppDeleteState.render(config)
   └── DeleteStateRenderer.render(config)
       └── Mostrar confirmación
       └── Mostrar acción
       └── Retornar DeleteStateView
   
2. MiniAppDeleteState.delete(id)
   └── DeleteActionManager.delete(id)
       └── Eliminar contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppDeleteState

```kotlin
class MiniAppDeleteState(
    private val renderer: DeleteStateRenderer,
    private val state: DeleteState,
    private val actionManager: DeleteActionManager,
    private val notifier: DeleteStateNotifier
) {
    /**
     * Renderiza un estado de eliminación.
     */
    @Composable
    fun Render(config: DeleteStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Elimina contenido.
     */
    suspend fun delete(id: String): Boolean {
        return actionManager.delete(id)
    }
    
    /**
     * Obtiene el contenido a eliminar.
     */
    fun getDeleteContent(): String? {
        return state.getDeleteContent()
    }
    
    /**
     * Establece el contenido a eliminar.
     */
    fun setDeleteContent(id: String) {
        state.setDeleteContent(id)
        notifier.notifyChanged(id)
    }
}

data class DeleteStateConfig(
    val showWarning: Boolean = true
)
```

### DeleteStateRenderer

```kotlin
class DeleteStateRenderer {
    
    @Composable
    fun Render(config: DeleteStateConfig?) {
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
                imageVector = Icons.Default.Delete,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Eliminar",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Advertencia
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "¿Estás seguro de que deseas eliminar este elemento? Esta acción no se puede deshacer.",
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
                    onClick = { /* Eliminar */ },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Eliminar")
                }
            }
        }
    }
}
```

### DeleteState

```kotlin
class DeleteState {
    private var deleteContent: String? = null
    
    fun setDeleteContent(id: String) {
        deleteContent = id
    }
    
    fun getDeleteContent(): String? {
        return deleteContent
    }
}
```

### DeleteActionManager

```kotlin
class DeleteActionManager(
    private val httpClient: HttpClient
) {
    suspend fun delete(id: String): Boolean {
        // Eliminar contenido
        return true
    }
}
```

### DeleteStateNotifier

```kotlin
class DeleteStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun DeleteStateScreen(
    viewModel: DeleteStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppDeleteState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class DeleteStateException(message: String) : Exception(message) {
    class DeleteFailed(message: String) : DeleteStateException(message)
    class InvalidId(message: String) : DeleteStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **Eliminación:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Eliminación eficiente** — eliminación optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de ID** — ID válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppDeleteState`
2. Implementar `DeleteStateRenderer`
3. Implementar `DeleteState`
4. Implementar `DeleteActionManager`
5. Implementar `DeleteStateNotifier`
6. Tests unitarios
