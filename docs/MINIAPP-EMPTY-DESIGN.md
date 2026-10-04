# Diseño: MiniAppEmpty

## Visión general

El MiniAppEmpty es el componente que gestiona los estados vacíos de las mini-apps. Proporciona pantallas de estado vacío con iconos, mensajes y acciones.

## Responsabilidades

1. **Renderizar** estados vacíos definidos en YAML
2. **Mostrar** iconos y mensajes
3. **Gestionar** acciones de estado vacío
4. **Personalizar** según el contexto

## Arquitectura

```
MiniAppEmpty
├── EmptyRenderer (renderizador de estados vacíos)
├── EmptyState (estado vacío)
├── EmptyActionManager (gestor de acciones)
└── EmptyIconProvider (proveedor de iconos)
```

## Flujo de estado vacío

```
1. MiniAppEmpty.render(screen)
   └── EmptyRenderer.render(screen)
       └── Obtener configuración de estado vacío
       └── Mostrar icono
       └── Mostrar mensaje
       └── Mostrar acción
       └── Retornar EmptyView
   
2. MiniAppEmpty.executeAction(action)
   └── EmptyActionManager.execute(action)
       └── Navegar
       └── Recargar
       └── Crear nuevo
```

## Componentes

### MiniAppEmpty

```kotlin
class MiniAppEmpty(
    private val renderer: EmptyRenderer,
    private val state: EmptyState,
    private val actionManager: EmptyActionManager,
    private val iconProvider: EmptyIconProvider
) {
    /**
     * Renderiza un estado vacío.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Ejecuta una acción de estado vacío.
     */
    fun executeAction(action: Action) {
        actionManager.execute(action)
    }
    
    /**
     * Obtiene el icono de estado vacío.
     */
    fun getIcon(screen: Screen): ImageVector {
        return iconProvider.getIcon(screen.empty?.icon)
    }
    
    /**
     * Obtiene el mensaje de estado vacío.
     */
    fun getMessage(screen: Screen): String {
        return screen.empty?.title ?: "No items found"
    }
}
```

### EmptyRenderer

```kotlin
class EmptyRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = getIcon(screen),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = screen.empty?.title ?: "No items found",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Mensaje
            screen.empty?.message?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // Acción
            screen.empty?.actionLabel?.let { actionLabel ->
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* Ejecutar acción */ }
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
    
    private fun getIcon(screen: Screen): ImageVector {
        return when (screen.empty?.icon) {
            "inbox" -> Icons.Default.Inbox
            "search" -> Icons.Default.Search
            "error" -> Icons.Default.Error
            else -> Icons.Default.Info
        }
    }
}
```

### EmptyState

```kotlin
class EmptyState {
    private var isEmpty = false
    private var icon: String? = null
    private var title: String? = null
    private var message: String? = null
    private var actionLabel: String? = null
    
    fun setEmpty(isEmpty: Boolean, config: EmptyConfig? = null) {
        this.isEmpty = isEmpty
        this.icon = config?.icon
        this.title = config?.title
        this.message = config?.message
        this.actionLabel = config?.actionLabel
    }
    
    fun isEmpty(): Boolean {
        return isEmpty
    }
    
    fun getIcon(): String? {
        return icon
    }
    
    fun getTitle(): String? {
        return title
    }
    
    fun getMessage(): String? {
        return message
    }
    
    fun getActionLabel(): String? {
        return actionLabel
    }
    
    fun clear() {
        isEmpty = false
        icon = null
        title = null
        message = null
        actionLabel = null
    }
}

data class EmptyConfig(
    val icon: String?,
    val title: String,
    val message: String?,
    val actionLabel: String?
)
```

### EmptyActionManager

```kotlin
class EmptyActionManager(
    private val navController: NavController
) {
    fun execute(action: Action) {
        when (action.type) {
            ActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            ActionType.REFRESH -> { /* Recargar */ }
            ActionType.CREATE -> { /* Crear nuevo */ }
            else -> { /* No-op */ }
        }
    }
}
```

### EmptyIconProvider

```kotlin
class EmptyIconProvider {
    
    fun getIcon(iconName: String?): ImageVector {
        return when (iconName) {
            "inbox" -> Icons.Default.Inbox
            "search" -> Icons.Default.Search
            "error" -> Icons.Default.Error
            "warning" -> Icons.Default.Warning
            "info" -> Icons.Default.Info
            else -> Icons.Default.Info
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun EmptyScreen(
    viewModel: EmptyViewModel = koinViewModel()
) {
    val isEmpty by viewModel.isEmpty.collectAsState()
    val emptyConfig by viewModel.emptyConfig.collectAsState()
    
    if (isEmpty) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = EmptyIconProvider().getIcon(emptyConfig?.icon),
                contentDescription = null,
                modifier = Modifier.size(64.dp)
            )
            
            Text(
                text = emptyConfig?.title ?: "No items found",
                style = MaterialTheme.typography.titleMedium
            )
            
            emptyConfig?.message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            emptyConfig?.actionLabel?.let {
                Button(onClick = { viewModel.executeAction() }) {
                    Text(it)
                }
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class EmptyException(message: String) : Exception(message) {
    class InvalidIcon(message: String) : EmptyException(message)
    class InvalidAction(message: String) : EmptyException(message)
    class RenderFailed(message: String) : EmptyException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Ejecución de acción:** < 10ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado condicional** — solo renderizar si está vacío
3. **Iconos predefinidos** — iconos en memoria

## Seguridad

1. **Validación de icono** — icono válido
2. **Validación de acción** — acción válida
3. **Escape de HTML** — evitar XSS en mensajes

## Próximos pasos

1. Implementar `MiniAppEmpty`
2. Implementar `EmptyRenderer`
3. Implementar `EmptyState`
4. Implementar `EmptyActionManager`
5. Implementar `EmptyIconProvider`
6. Tests unitarios
