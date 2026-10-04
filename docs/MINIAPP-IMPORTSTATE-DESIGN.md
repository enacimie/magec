# Diseño: MiniAppImportState

## Visión general

El MiniAppImportState es el componente que gestiona los estados de importación de las mini-apps. Proporciona diálogos de importación con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de importación definidos en YAML
2. **Mostrar** opciones de importación
3. **Gestionar** acción de importación
4. **Notificar** cambios de importación

## Arquitectura

```
MiniAppImportState
├── ImportStateRenderer (renderador de estados)
├── ImportState (estado de importación)
├── ImportActionManager (gestor de acciones)
└── ImportStateNotifier (notificador de estados)
```

## Flujo de estado de importación

```
1. MiniAppImportState.render(config)
   └── ImportStateRenderer.render(config)
       └── Mostrar opciones de importación
       └── Mostrar acción
       └── Retornar ImportStateView
   
2. MiniAppImportState.import(data)
   └── ImportActionManager.import(data)
       └── Importar contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppImportState

```kotlin
class MiniAppImportState(
    private val renderer: ImportStateRenderer,
    private val state: ImportState,
    private val actionManager: ImportActionManager,
    private val notifier: ImportStateNotifier
) {
    /**
     * Renderiza un estado de importación.
     */
    @Composable
    fun Render(config: ImportStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Importa contenido.
     */
    suspend fun import(data: ImportData): Boolean {
        return actionManager.import(data)
    }
    
    /**
     * Obtiene el contenido importado.
     */
    fun getImportContent(): ImportData? {
        return state.getImportContent()
    }
    
    /**
     * Establece el contenido importado.
     */
    fun setImportContent(data: ImportData) {
        state.setImportContent(data)
        notifier.notifyChanged(data)
    }
}

data class ImportStateConfig(
    val showPreview: Boolean = true
)

data class ImportData(
    val source: ImportSource,
    val content: String
)

enum class ImportSource {
    FILE,
    URL,
    CLIPBOARD
}
```

### ImportStateRenderer

```kotlin
class ImportStateRenderer {
    
    @Composable
    fun Render(config: ImportStateConfig?) {
        val showPreview = config?.showPreview ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Título
            Text(
                text = "Importar",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Opciones de fuente
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Selecciona la fuente:",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Botones de fuente
            Column {
                ImportSource.values().forEach { source ->
                    OutlinedButton(
                        onClick = { /* Seleccionar fuente */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when (source) {
                                ImportSource.FILE -> "Desde archivo"
                                ImportSource.URL -> "Desde URL"
                                ImportSource.CLIPBOARD -> "Desde portapapeles"
                            }
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            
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
                            text = "Vista previa",
                            style = MaterialTheme.typography.titleSmall
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Contenido a importar...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // Acción de importación
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Importar */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Importar")
            }
        }
    }
}
```

### ImportState

```kotlin
class ImportState {
    private var importContent: ImportData? = null
    
    fun setImportContent(data: ImportData) {
        importContent = data
    }
    
    fun getImportContent(): ImportData? {
        return importContent
    }
}
```

### ImportActionManager

```kotlin
class ImportActionManager(
    private val context: Context
) {
    suspend fun import(data: ImportData): Boolean {
        // Importar contenido
        return true
    }
}
```

### ImportStateNotifier

```kotlin
class ImportStateNotifier {
    
    fun notifyChanged(data: ImportData) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ImportStateScreen(
    viewModel: ImportStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppImportState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class ImportStateException(message: String) : Exception(message) {
    class ImportFailed(message: String) : ImportStateException(message)
    class InvalidSource(message: String) : ImportStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **Importación:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Importación eficiente** — importación optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de fuente** — fuente válida
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppImportState`
2. Implementar `ImportStateRenderer`
3. Implementar `ImportState`
4. Implementar `ImportActionManager`
5. Implementar `ImportStateNotifier`
6. Tests unitarios
