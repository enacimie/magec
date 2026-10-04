# Diseño: MiniAppDuplicateState

## Visión general

El MiniAppDuplicateState es el componente que gestiona los estados de duplicación de las mini-apps. Proporciona diálogos de duplicación con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de duplicación definidos en YAML
2. **Mostrar** confirmación de duplicación
3. **Gestionar** acción de duplicación
4. **Notificar** cambios de duplicación

## Arquitectura

```
MiniAppDuplicateState
├── DuplicateStateRenderer (renderador de estados)
├── DuplicateState (estado de duplicación)
├── DuplicateActionManager (gestor de acciones)
└── DuplicateStateNotifier (notificador de estados)
```

## Flujo de estado de duplicación

```
1. MiniAppDuplicateState.render(config)
   └── DuplicateStateRenderer.render(config)
       └── Mostrar confirmación
       └── Mostrar acción
       └── Retornar DuplicateStateView
   
2. MiniAppDuplicateState.duplicate(id)
   └── DuplicateActionManager.duplicate(id)
       └── Duplicar contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppDuplicateState

```kotlin
class MiniAppDuplicateState(
    private val renderer: DuplicateStateRenderer,
    private val state: DuplicateState,
    private val actionManager: DuplicateActionManager,
    private val notifier: DuplicateStateNotifier
) {
    /**
     * Renderiza un estado de duplicación.
     */
    @Composable
    fun Render(config: DuplicateStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Duplica contenido.
     */
    suspend fun duplicate(id: String): Boolean {
        return actionManager.duplicate(id)
    }
    
    /**
     * Obtiene el contenido a duplicar.
     */
    fun getDuplicateContent(): String? {
        return state.getDuplicateContent()
    }
    
    /**
     * Establece el contenido a duplicar.
     */
    fun setDuplicateContent(id: String) {
        state.setDuplicateContent(id)
        notifier.notifyChanged(id)
    }
}

data class DuplicateStateConfig(
    val showWarning: Boolean = true
)
```

### DuplicateStateRenderer

```kotlin
class DuplicateStateRenderer {
    
    @Composable
    fun Render(config: DuplicateStateConfig?) {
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
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Duplicar",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Advertencia
            if (showWarning) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "¿Estás seguro de que deseas duplicar este elemento? Se creará una copia idéntica.",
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
                    onClick = { /* Duplicar */ },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Duplicar")
                }
            }
        }
    }
}
```

### DuplicateState

```kotlin
class DuplicateState {
    private var duplicateContent: String? = null
    
    fun setDuplicateContent(id: String) {
        duplicateContent = id
    }
    
    fun getDuplicateContent(): String? {
        return duplicateContent
    }
}
```

### DuplicateActionManager

```kotlin
class DuplicateActionManager(
    private val httpClient: HttpClient
) {
    suspend fun duplicate(id: String): Boolean {
        // Duplicar contenido
        return true
    }
}
```

### DuplicateStateNotifier

```kotlin
class DuplicateStateNotifier {
    
    fun notifyChanged(id: String) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun DuplicateStateScreen(
    viewModel: DuplicateStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppDuplicateState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class DuplicateStateException(message: String) : Exception(message) {
    class DuplicateFailed(message: String) : DuplicateStateException(message)
    class InvalidId(message: String) : DuplicateStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **Duplicación:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Duplicación eficiente** — duplicación optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de ID** — ID válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppDuplicateState`
2. Implementar `DuplicateStateRenderer`
3. Implementar `DuplicateState`
4. Implementar `DuplicateActionManager`
5. Implementar `DuplicateStateNotifier`
6. Tests unitarios
