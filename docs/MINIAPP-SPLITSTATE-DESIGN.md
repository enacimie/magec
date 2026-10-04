# Diseño: MiniAppSplitState

## Visión general

El MiniAppSplitState es el componente que gestiona los estados de división de las mini-apps. Proporciona diálogos de división con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de división definidos en YAML
2. **Mostrar** opciones de división
3. **Gestionar** acción de división
4. **Notificar** cambios de división

## Arquitectura

```
MiniAppSplitState
├── SplitStateRenderer (renderador de estados)
├── SplitState (estado de división)
├── SplitActionManager (gestor de acciones)
└── SplitStateNotifier (notificador de estados)
```

## Flujo de estado de división

```
1. MiniAppSplitState.render(config)
   └── SplitStateRenderer.render(config)
       └── Mostrar opciones de división
       └── Mostrar acción
       └── Retornar SplitStateView
   
2. MiniAppSplitState.split(data)
   └── SplitActionManager.split(data)
       └── Dividir contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppSplitState

```kotlin
class MiniAppSplitState(
    private val renderer: SplitStateRenderer,
    private val state: SplitState,
    private val actionManager: SplitActionManager,
    private val notifier: SplitStateNotifier
) {
    /**
     * Renderiza un estado de división.
     */
    @Composable
    fun Render(config: SplitStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Divide contenido.
     */
    suspend fun split(data: SplitData): Boolean {
        return actionManager.split(data)
    }
    
    /**
     * Obtiene el contenido a dividir.
     */
    fun getSplitContent(): SplitData? {
        return state.getSplitContent()
    }
    
    /**
     * Establece el contenido a dividir.
     */
    fun setSplitContent(data: SplitData) {
        state.setSplitContent(data)
        notifier.notifyChanged(data)
    }
}

data class SplitStateConfig(
    val showPreview: Boolean = true
)

data class SplitData(
    val source: String,
    val parts: List<String>
)
```

### SplitStateRenderer

```kotlin
class SplitStateRenderer {
    
    @Composable
    fun Render(config: SplitStateConfig?) {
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
                imageVector = Icons.Default.CallSplit,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Dividir",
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
                            text = "Vista previa de división",
                            style = MaterialTheme.typography.titleSmall
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Se dividirá el contenido en partes.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // Acción de división
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Dividir */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Dividir")
            }
        }
    }
}
```

### SplitState

```kotlin
class SplitState {
    private var splitContent: SplitData? = null
    
    fun setSplitContent(data: SplitData) {
        splitContent = data
    }
    
    fun getSplitContent(): SplitData? {
        return splitContent
    }
}
```

### SplitActionManager

```kotlin
class SplitActionManager(
    private val httpClient: HttpClient
) {
    suspend fun split(data: SplitData): Boolean {
        // Dividir contenido
        return true
    }
}
```

### SplitStateNotifier

```kotlin
class SplitStateNotifier {
    
    fun notifyChanged(data: SplitData) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SplitStateScreen(
    viewModel: SplitStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppSplitState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class SplitStateException(message: String) : Exception(message) {
    class SplitFailed(message: String) : SplitStateException(message)
    class InvalidData(message: String) : SplitStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **División:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **División eficiente** — división optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de datos** — datos válidos
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppSplitState`
2. Implementar `SplitStateRenderer`
3. Implementar `SplitState`
4. Implementar `SplitActionManager`
5. Implementar `SplitStateNotifier`
6. Tests unitarios
