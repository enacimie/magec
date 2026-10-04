# Diseño: MiniAppMergeState

## Visión general

El MiniAppMergeState es el componente que gestiona los estados de fusión de las mini-apps. Proporciona diálogos de fusión con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de fusión definidos en YAML
2. **Mostrar** opciones de fusión
3. **Gestionar** acción de fusión
4. **Notificar** cambios de fusión

## Arquitectura

```
MiniAppMergeState
├── MergeStateRenderer (renderador de estados)
├── MergeState (estado de fusión)
├── MergeActionManager (gestor de acciones)
└── MergeStateNotifier (notificador de estados)
```

## Flujo de estado de fusión

```
1. MiniAppMergeState.render(config)
   └── MergeStateRenderer.render(config)
       └── Mostrar opciones de fusión
       └── Mostrar acción
       └── Retornar MergeStateView
   
2. MiniAppMergeState.merge(data)
   └── MergeActionManager.merge(data)
       └── Fusionar contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppMergeState

```kotlin
class MiniAppMergeState(
    private val renderer: MergeStateRenderer,
    private val state: MergeState,
    private val actionManager: MergeActionManager,
    private val notifier: MergeStateNotifier
) {
    /**
     * Renderiza un estado de fusión.
     */
    @Composable
    fun Render(config: MergeStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Fusiona contenido.
     */
    suspend fun merge(data: MergeData): Boolean {
        return actionManager.merge(data)
    }
    
    /**
     * Obtiene el contenido a fusionar.
     */
    fun getMergeContent(): MergeData? {
        return state.getMergeContent()
    }
    
    /**
     * Establece el contenido a fusionar.
     */
    fun setMergeContent(data: MergeData) {
        state.setMergeContent(data)
        notifier.notifyChanged(data)
    }
}

data class MergeStateConfig(
    val showPreview: Boolean = true
)

data class MergeData(
    val source: String,
    val target: String,
    val conflicts: List<String>
}
```

### MergeStateRenderer

```kotlin
class MergeStateRenderer {
    
    @Composable
    fun Render(config: MergeStateConfig?) {
        val showPreview = config?.showPreview ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.MergeType,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Fusionar",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Vista previa
            if (showPreview) {
                Spacer(modifier = Modifier.height(16.dp))
                
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Vista previa de fusión",
                            style = MaterialTheme.typography.titleSmall
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Se fusionarán los cambios seleccionados.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // Acción de fusión
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Fusionar */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Fusionar")
            }
        }
    }
}
```

### MergeState

```kotlin
class MergeState {
    private var mergeContent: MergeData? = null
    
    fun setMergeContent(data: MergeData) {
        mergeContent = data
    }
    
    fun getMergeContent(): MergeData? {
        return mergeContent
    }
}
```

### MergeActionManager

```kotlin
class MergeActionManager(
    private val httpClient: HttpClient
) {
    suspend fun merge(data: MergeData): Boolean {
        // Fusionar contenido
        return true
    }
}
```

### MergeStateNotifier

```kotlin
class MergeStateNotifier {
    
    fun notifyChanged(data: MergeData) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun MergeStateScreen(
    viewModel: MergeStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppMergeState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class MergeStateException(message: String) : Exception(message) {
    class MergeFailed(message: String) : MergeStateException(message)
    class InvalidData(message: String) : MergeStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **Fusión:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Fusión eficiente** — fusión optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de datos** — datos válidos
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppMergeState`
2. Implementar `MergeStateRenderer`
3. Implementar `MergeState`
4. Implementar `MergeActionManager`
5. Implementar `MergeStateNotifier`
6. Tests unitarios
