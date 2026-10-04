# Diseño: MiniAppExportState

## Visión general

El MiniAppExportState es el componente que gestiona los estados de exportación de las mini-apps. Proporciona diálogos de exportación con opciones y acciones.

## Responsabilidades
1. **Renderizar** estados de exportación definidos en YAML
2. **Mostrar** opciones de exportación
3. **Gestionar** acción de exportación
4. **Notificar** cambios de exportación

## Arquitectura

```
MiniAppExportState
├── ExportStateRenderer (renderador de estados)
├── ExportState (estado de exportación)
├── ExportActionManager (gestor de acciones)
└── ExportStateNotifier (notificador de estados)
```

## Flujo de estado de exportación

```
1. MiniAppExportState.render(config)
   └── ExportStateRenderer.render(config)
       └── Mostrar opciones de exportación
       └── Mostrar acción
       └── Retornar ExportStateView
   
2. MiniAppExportState.export(data)
   └── ExportActionManager.export(data)
       └── Exportar contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppExportState

```kotlin
class MiniAppExportState(
    private val renderer: ExportStateRenderer,
    private val state: ExportState,
    private val actionManager: ExportActionManager,
    private val notifier: ExportStateNotifier
) {
    /**
     * Renderiza un estado de exportación.
     */
    @Composable
    fun Render(config: ExportStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Exporta contenido.
     */
    suspend fun export(data: ExportData): Boolean {
        return actionManager.export(data)
    }
    
    /**
     * Obtiene el contenido a exportar.
     */
    fun getExportContent(): ExportData? {
        return state.getExportContent()
    }
    
    /**
     * Establece el contenido a exportar.
     */
    fun setExportContent(data: ExportData) {
        state.setExportContent(data)
        notifier.notifyChanged(data)
    }
}

data class ExportStateConfig(
    val showPreview: Boolean = true
)

data class ExportData(
    val format: ExportFormat,
    val content: String
)

enum class ExportFormat {
    PDF,
    CSV,
    JSON,
    XML
}
```

### ExportStateRenderer

```kotlin
class ExportStateRenderer {
    
    @Composable
    fun Render(config: ExportStateConfig?) {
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
                text = "Exportar",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Opciones de formato
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Selecciona el formato:",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Botones de formato
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExportFormat.values().forEach { format ->
                    FilterChip(
                        selected = false,
                        onClick = { /* Seleccionar formato */ },
                        label = { Text(format.name) }
                    )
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
                            text = "Contenido a exportar...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // Acción de exportación
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Exportar */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Exportar")
            }
        }
    }
}
```

### ExportState

```kotlin
class ExportState {
    private var exportContent: ExportData? = null
    
    fun setExportContent(data: ExportData) {
        exportContent = data
    }
    
    fun getExportContent(): ExportData? {
        return exportContent
    }
}
```

### ExportActionManager

```kotlin
class ExportActionManager(
    private val context: Context
) {
    suspend fun export(data: ExportData): Boolean {
        // Exportar contenido
        return true
    }
}
```

### ExportStateNotifier

```kotlin
class ExportStateNotifier {
    
    fun notifyChanged(data: ExportData) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ExportStateScreen(
    viewModel: ExportStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppExportState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class ExportStateException(message: String) : Exception(message) {
    class ExportFailed(message: String) : ExportStateException(message)
    class InvalidFormat(message: String) : ExportStateException(message)
}
```

## Rendimiento

### Objetivos
- **Renderizado:** < 50ms
- **Exportación:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Exportación eficiente** — exportación optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de formato** — formato válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppExportState`
2. Implementar `ExportStateRenderer`
3. Implementar `ExportState`
4. Implementar `ExportActionManager`
5. Implementar `ExportStateNotifier`
6. Tests unitarios
