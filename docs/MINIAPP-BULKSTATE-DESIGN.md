# Diseño: MiniAppBulkState

## Visión general

El MiniAppBulkState es el componente que gestiona los estados de operaciones en lote de las mini-apps. Proporciona selección múltiple y operaciones masivas.

## Responsabilidades
1. **Renderizar** estados de operaciones en lote definidos en YAML
2. **Mostrar** opciones de operaciones masivas
3. **Gestionar** selección múltiple
4. **Notificar** cambios de selección

## Arquitectura

```
MiniAppBulkState
├── BulkStateRenderer (renderador de estados)
├── BulkState (estado de selección)
├── BulkActionManager (gestor de acciones)
└── BulkStateNotifier (notificador de estados)
```

## Flujo de estado de operación en lote

```
1. MiniAppBulkState.render(config)
   └── BulkStateRenderer.render(config)
       └── Mostrar selección múltiple
       └── Mostrar acciones masivas
       └── Retornar BulkStateView
   
2. MiniAppBulkState.execute(action)
   └── BulkActionManager.execute(action)
       └── Ejecutar operación masiva
       └── Retornar Boolean
```

## Componentes

### MiniAppBulkState

```kotlin
class MiniAppBulkState(
    private val renderer: BulkStateRenderer,
    private val state: BulkState,
    private val actionManager: BulkActionManager,
    private val notifier: BulkStateNotifier
) {
    /**
     * Renderiza un estado de operación en lote.
     */
    @Composable
    fun Render(config: BulkStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Ejecuta una operación masiva.
     */
    suspend fun execute(action: BulkAction): Boolean {
        return actionManager.execute(action)
    }
    
    /**
     * Selecciona un ítem.
     */
    fun select(id: String) {
        state.select(id)
        notifier.notifyChanged(state.getSelected())
    }
    
    /**
     * Deselecciona un ítem.
     */
    fun deselect(id: String) {
        state.deselect(id)
        notifier.notifyChanged(state.getSelected())
    }
    
    /**
     * Selecciona todos los ítems.
     */
    fun selectAll(ids: List<String>) {
        state.selectAll(ids)
        notifier.notifyChanged(state.getSelected())
    }
    
    /**
     * Limpia la selección.
     */
    fun clearSelection() {
        state.clear()
        notifier.notifyChanged(emptySet())
    }
    
    /**
     * Obtiene los ítems seleccionados.
     */
    fun getSelected(): Set<String> {
        return state.getSelected()
    }
    
    /**
     * Verifica si hay ítems seleccionados.
     */
    fun hasSelection(): Boolean {
        return state.getSelected().isNotEmpty()
    }
}

data class BulkStateConfig(
    val showSelectAll: Boolean = true,
    val actions: List<BulkAction> = emptyList()
)

data class BulkAction(
    val type: BulkActionType,
    val label: String
)

enum class BulkActionType {
    DELETE,
    ARCHIVE,
    EXPORT,
    SHARE
}
```

### BulkStateRenderer

```kotlin
class BulkStateRenderer {
    
    @Composable
    fun Render(config: BulkStateConfig?) {
        val showSelectAll = config?.showSelectAll ?: true
        val actions = config?.actions ?: emptyList()
        
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Barra de acciones
            if (actions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSelectAll) {
                        TextButton(
                            onClick = { /* Seleccionar todo */ }
                        ) {
                            Text("Seleccionar todo")
                        }
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    
                    actions.forEach { action ->
                        TextButton(
                            onClick = { /* Ejecutar acción */ }
                        ) {
                            Text(action.label)
                        }
                    }
                }
            }
            
            // Lista de ítems con selección
            // ...
        }
    }
}
```

### BulkState

```kotlin
class BulkState {
    private val selected = mutableSetOf<String>()
    
    fun select(id: String) {
        selected.add(id)
    }
    
    fun deselect(id: String) {
        selected.remove(id)
    }
    
    fun selectAll(ids: List<String>) {
        selected.addAll(ids)
    }
    
    fun getSelected(): Set<String> {
        return selected.toSet()
    }
    
    fun clear() {
        selected.clear()
    }
    
    fun isSelected(id: String): Boolean {
        return selected.contains(id)
    }
}
```

### BulkActionManager

```kotlin
class BulkActionManager(
    private val httpClient: HttpClient
) {
    suspend fun execute(action: BulkAction): Boolean {
        // Ejecutar operación masiva
        return true
    }
}
```

### BulkStateNotifier

```kotlin
class BulkStateNotifier {
    
    fun notifyChanged(selected: Set<String>) {
        // Notificar cambio de selección
    }
}
```

## Integración con UI

```kotlin
@Composable
fun BulkStateScreen(
    viewModel: BulkStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val selected by viewModel.selected.collectAsState()
    
    MiniAppBulkState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class BulkStateException(message: String) : Exception(message) {
    class ActionFailed(message: String) : BulkStateException(message)
    class InvalidSelection(message: String) : BulkStateException(message)
}
```

## Rendimiento
- **Renderizado:** < 50ms
- **Operación:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones
1. **Caché de estado** — estado en memoria
2. **Operación eficiente** — operación optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad
1. **Validación de selección** — selección válida
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos
1. Implementar `MiniAppBulkState`
2. Implementar `BulkStateRenderer`
3. Implementar `BulkState`
4. Implementar `BulkActionManager`
5. Implementar `BulkStateNotifier`
6. Tests unitarios
