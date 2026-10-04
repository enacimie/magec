# Diseño: MiniAppConflictState

## Visión general

El MiniAppConflictState es el componente que gestiona los estados de conflicto de las mini-apps. Proporciona resolución de conflictos con opciones y acciones.

## Responsabilidades

1. **Renderizar** estados de conflicto definidos en YAML
2. **Mostrar** opciones de resolución
3. **Gestionar** resolución de conflictos
4. **Notificar** cambios de conflicto

## Arquitectura

```
MiniAppConflictState
├── ConflictStateRenderer (renderador de estados)
├── ConflictState (estado de conflicto)
├── ConflictResolver (resolutor de conflictos)
└── ConflictStateNotifier (notificador de estados)
```

## Flujo de estado de conflicto

```
1. MiniAppConflictState.render(conflict, config)
   └── ConflictStateRenderer.render(conflict, config)
       └── Mostrar opciones de resolución
       └── Mostrar acción
       └── Retornar ConflictStateView
   
2. MiniAppConflictState.resolve(strategy)
   └── ConflictResolver.resolve(strategy)
       └── Resolver conflicto
       └── Retornar Boolean
```

## Componentes

### MiniAppConflictState

```kotlin
class MiniAppConflictState(
    private val renderer: ConflictStateRenderer,
    private val state: ConflictState,
    private val resolver: ConflictResolver,
    private val notifier: ConflictStateNotifier
) {
    /**
     * Renderiza un estado de conflicto.
     */
    @Composable
    fun Render(conflict: ConflictData, config: ConflictStateConfig? = null) {
        renderer.Render(conflict, config)
    }
    
    /**
     * Resuelve el conflicto.
     */
    suspend fun resolve(strategy: ConflictStrategy): Boolean {
        return resolver.resolve(strategy)
    }
    
    /**
     * Obtiene el conflicto actual.
     */
    fun getConflict(): ConflictData? {
        return state.getConflict()
    }
    
    /**
     * Verifica si hay un conflicto.
     */
    fun hasConflict(): Boolean {
        return state.hasConflict()
    }
}

data class ConflictData(
    val id: String,
    val localVersion: String,
    val remoteVersion: String,
    val field: String
)

data class ConflictStateConfig(
    val showMergeOption: Boolean = true
)

enum class ConflictStrategy {
    LOCAL_WINS,
    REMOTE_WINS,
    MERGE
}
```

### ConflictStateRenderer

```kotlin
class ConflictStateRenderer {
    
    @Composable
    fun Render(conflict: ConflictData, config: ConflictStateConfig?) {
        val showMergeOption = config?.showMergeOption ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Conflicto de datos",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Mensaje
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Se detectó un conflicto en el campo '${conflict.field}'.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Opciones de resolución
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = { /* Local wins */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Usar versión local")
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Button(
                onClick = { /* Remote wins */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Usar versión remota")
            }
            
            if (showMergeOption) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { /* Merge */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fusionar versiones")
                }
            }
        }
    }
}
```

### ConflictState

```kotlin
class ConflictState {
    private var conflict: ConflictData? = null
    
    fun setConflict(conflict: ConflictData) {
        this.conflict = conflict
    }
    
    fun getConflict(): ConflictData? {
        return conflict
    }
    
    fun hasConflict(): Boolean {
        return conflict != null
    }
    
    fun clear() {
        conflict = null
    }
}
```

### ConflictResolver

```kotlin
class ConflictResolver {
    suspend fun resolve(strategy: ConflictStrategy): Boolean {
        // Resolver conflicto según estrategia
        return true
    }
}
```

### ConflictStateNotifier

```kotlin
class ConflictStateNotifier {
    
    fun notifyChanged(conflict: ConflictData) {
        // Notificar cambio de conflicto
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ConflictStateScreen(
    viewModel: ConflictStateViewModel = koinViewModel()
) {
    val conflict by viewModel.conflict.collectAsState()
    val config by viewModel.config.collectAsState()
    
    conflict?.let {
        MiniAppConflictState.Render(it, config)
    }
}
```

## Manejo de errores

```kotlin
sealed class ConflictStateException(message: String) : Exception(message) {
    class InvalidConflict(message: String) : ConflictStateException(message)
    class ResolutionFailed(message: String) : ConflictStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Resolución:** Depende del conflicto
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Resolución eficiente** — resolución optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de conflicto** — conflicto válido
2. **Validación de estrategia** — estrategia válida
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppConflictState`
2. Implementar `ConflictStateRenderer`
3. Implementar `ConflictState`
4. Implementar `ConflictResolver`
5. Implementar `ConflictStateNotifier`
6. Tests unitarios
