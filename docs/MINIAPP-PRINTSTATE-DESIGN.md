# Diseño: MiniAppPrintState

## Visión general

El MiniAppPrintState es el componente que gestiona los estados de impresión de las mini-apps. Proporciona diálogos de impresión con opciones y acciones.

## Responsabilidades

1. **Renderizar** estados de impresión definidos en YAML
2. **Mostrar** opciones de impresión
3. **Gestionar** acción de impresión
4. **Notificar** cambios de impresión

## Arquitectura

```
MiniAppPrintState
├── PrintStateRenderer (renderador de estados)
├── PrintState (estado de impresión)
├── PrintActionManager (gestor de acciones)
└── PrintStateNotifier (notificador de estados)
```

## Flujo de estado de impresión

```
1. MiniAppPrintState.render(config)
   └── PrintStateRenderer.render(config)
       └── Mostrar opciones de impresión
       └── Mostrar acción
       └── Retornar PrintStateView
   
2. MiniAppPrintState.print(data)
   └── PrintActionManager.print(data)
       └── Imprimir contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppPrintState

```kotlin
class MiniAppPrintState(
    private val renderer: PrintStateRenderer,
    private val state: PrintState,
    private val actionManager: PrintActionManager,
    private val notifier: PrintStateNotifier
) {
    /**
     * Renderiza un estado de impresión.
     */
    @Composable
    fun Render(config: PrintStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Imprime contenido.
     */
    suspend fun print(data: PrintData): Boolean {
        return actionManager.print(data)
    }
    
    /**
     * Obtiene el contenido a imprimir.
     */
    fun getPrintContent(): PrintData? {
        return state.getPrintContent()
    }
    
    /**
     * Establece el contenido a imprimir.
     */
    fun setPrintContent(data: PrintData) {
        state.setPrintContent(data)
        notifier.notifyChanged(data)
    }
}

data class PrintStateConfig(
    val showPreview: Boolean = true
)

data class PrintData(
    val title: String,
    val content: String
}
```

### PrintStateRenderer

```kotlin
class PrintStateRenderer {
    
    @Composable
    fun Render(config: PrintStateConfig?) {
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
                text = "Imprimir",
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
                            text = "Vista previa",
                            style = MaterialTheme.typography.titleSmall
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Contenido a imprimir...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // Acción de impresión
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Imprimir */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Imprimir")
            }
        }
    }
}
```

### PrintState

```kotlin
class PrintState {
    private var printContent: PrintData? = null
    
    fun setPrintContent(data: PrintData) {
        printContent = data
    }
    
    fun getPrintContent(): PrintData? {
        return printContent
    }
}
```

### PrintActionManager

```kotlin
class PrintActionManager(
    private val context: Context
) {
    suspend fun print(data: PrintData): Boolean {
        // Imprimir contenido
        return true
    }
}
```

### PrintStateNotifier

```kotlin
class PrintStateNotifier {
    
    fun notifyChanged(data: PrintData) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun PrintStateScreen(
    viewModel: PrintStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppPrintState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class PrintStateException(message: String) : Exception(message) {
    class PrintFailed(message: String) : PrintStateException(message)
    class InvalidData(message: String) : PrintStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Impresión:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Impresión eficiente** — impresión optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de datos** — datos válidos
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppPrintState`
2. Implementar `PrintStateRenderer`
3. Implementar `PrintState`
4. Implementar `PrintActionManager`
5. Implementar `PrintStateNotifier`
6. Tests unitarios
