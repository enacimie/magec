# Diseño: MiniAppSortBar

## Visión general

El MiniAppSortBar es el componente que gestiona las barras de ordenación de las mini-apps. Proporciona ordenación con dirección y campos.

## Responsabilidades

1. **Renderizar** barras de ordenación definidas en YAML
2. **Gestionar** selección de ordenación
3. **Mostrar** campos de ordenación
4. **Notificar** cambios de ordenación

## Arquitectura

```
MiniAppSortBar
├── SortBarRenderer (renderador de barras)
├── SortBarState (estado de barra)
├── SortSelectionManager (gestor de selección)
└── SortBarNotifier (notificador de barras)
```

## Flujo de barra de ordenación

```
1. MiniAppSortBar.render(fields, config)
   └── SortBarRenderer.render(fields, config)
       └── Mostrar barra
       └── Configurar selección
       └── Retornar SortBarView
   
2. MiniAppSortBar.select(field, order)
   └── SortSelectionManager.select(field, order)
       └── Establecer selección
       └── Notificar cambio
```

## Componentes

### MiniAppSortBar

```kotlin
class MiniAppSortBar(
    private val renderer: SortBarRenderer,
    private val state: SortBarState,
    private val selectionManager: SortSelectionManager,
    private val notifier: SortBarNotifier
) {
    /**
     * Renderiza una barra de ordenación.
     */
    @Composable
    fun Render(fields: List<SortField>, config: SortBarConfig? = null) {
        renderer.Render(fields, config)
    }
    
    /**
     * Selecciona un campo de ordenación.
     */
    fun select(field: String, order: SortOrder) {
        selectionManager.select(field, order)
        notifier.notifyChanged(field, order)
    }
    
    /**
     * Obtiene la selección actual.
     */
    fun getSelection(): SortSelection? {
        return state.getSelection()
    }
    
    /**
     * Limpia la ordenación.
     */
    fun clear() {
        state.clear()
        notifier.notifyCleared()
    }
}

data class SortField(
    val field: String,
    val label: String
)

data class SortBarConfig(
    val defaultField: String? = null,
    val defaultOrder: SortOrder = SortOrder.ASCENDING
)

data class SortSelection(
    val field: String,
    val order: SortOrder
)

enum class SortOrder {
    ASCENDING,
    DESCENDING
}
```

### SortBarRenderer

```kotlin
class SortBarRenderer {
    
    @Composable
    fun Render(fields: List<SortField>, config: SortBarConfig?) {
        var selectedField by remember { mutableStateOf(config?.defaultField ?: fields.firstOrNull()?.field ?: "") }
        var sortOrder by remember { mutableStateOf(config?.defaultOrder ?: SortOrder.ASCENDING) }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sort by:",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Selector de campo
            ExposedDropdownMenuBox(
                expanded = false,
                onExpandedChange = { }
            ) {
                OutlinedTextField(
                    value = selectedField,
                    onValueChange = { },
                    readOnly = true,
                    modifier = Modifier.menuAnchor()
                )
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Botón de dirección
            IconButton(
                onClick = {
                    sortOrder = if (sortOrder == SortOrder.ASCENDING) SortOrder.DESCENDING else SortOrder.ASCENDING
                }
            ) {
                Icon(
                    imageVector = if (sortOrder == SortOrder.ASCENDING) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = sortOrder.name
                )
            }
        }
    }
}
```

### SortBarState

```kotlin
class SortBarState {
    private var selection: SortSelection? = null
    
    fun select(field: String, order: SortOrder) {
        selection = SortSelection(field, order)
    }
    
    fun getSelection(): SortSelection? {
        return selection
    }
    
    fun clear() {
        selection = null
    }
}
```

### SortSelectionManager

```kotlin
class SortSelectionManager(
    private val state: SortBarState
) {
    fun select(field: String, order: SortOrder) {
        state.select(field, order)
    }
}
```

### SortBarNotifier

```kotlin
class SortBarNotifier {
    
    fun notifyChanged(field: String, order: SortOrder) {
        // Notificar cambio de ordenación
    }
    
    fun notifyCleared() {
        // Notificar limpieza de ordenación
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SortBarScreen(
    viewModel: SortBarViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppSortBar.Render(fields, config)
}
```

## Manejo de errores

```kotlin
sealed class SortBarException(message: String) : Exception(message) {
    class InvalidField(message: String) : SortBarException(message)
    class InvalidOrder(message: String) : SortBarException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Selección:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de campo** — campo válido
2. **Validación de orden** — orden válido
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppSortBar`
2. Implementar `SortBarRenderer`
3. Implementar `SortBarState`
4. Implementar `SortSelectionManager`
5. Implementar `SortBarNotifier`
6. Tests unitarios
