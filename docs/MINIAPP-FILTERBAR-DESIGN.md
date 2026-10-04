# Diseño: MiniAppFilterBar

## Visión general

El MiniAppFilterBar es el componente que gestiona las barras de filtros de las mini-apps. Proporciona filtros con chips, selección y limpieza.

## Responsabilidades

1. **Renderizar** barras de filtros definidas en YAML
2. **Gestionar** selección de filtros
3. **Mostrar** chips de filtro
4. **Notificar** cambios de filtro

## Arquitectura

```
MiniAppFilterBar
├── FilterBarRenderer (renderizador de barras)
├── FilterBarState (estado de barra)
├── FilterSelectionManager (gestor de selección)
└── FilterBarNotifier (notificador de barras)
```

## Flujo de barra de filtros

```
1. MiniAppFilterBar.render(filters, config)
   └── FilterBarRenderer.render(filters, config)
       └── Mostrar barra
       └── Configurar selección
       └── Retornar FilterBarView
   
2. MiniAppFilterBar.select(filter, value)
   └── FilterSelectionManager.select(filter, value)
       └── Establecer selección
       └── Notificar cambio
```

## Componentes

### MiniAppFilterBar

```kotlin
class MiniAppFilterBar(
    private val renderer: FilterBarRenderer,
    private val state: FilterBarState,
    private val selectionManager: FilterSelectionManager,
    private val notifier: FilterBarNotifier
) {
    /**
     * Renderiza una barra de filtros.
     */
    @Composable
    fun Render(filters: List<FilterItem>, config: FilterBarConfig? = null) {
        renderer.Render(filters, config)
    }
    
    /**
     * Selecciona un filtro.
     */
    fun select(filter: String, value: String) {
        selectionManager.select(filter, value)
        notifier.notifyChanged(filter, value)
    }
    
    /**
     * Obtiene la selección de un filtro.
     */
    fun getSelection(filter: String): String? {
        return state.getSelection(filter)
    }
    
    /**
     * Limpia todos los filtros.
     */
    fun clear() {
        state.clear()
        notifier.notifyCleared()
    }
    
    /**
     * Verifica si hay filtros activos.
     */
    fun hasActiveFilters(): Boolean {
        return state.hasActiveFilters()
    }
}

data class FilterItem(
    val field: String,
    val label: String,
    val options: List<String>
)

data class FilterBarConfig(
    val showClearButton: Boolean = true,
    val scrollable: Boolean = true
)
```

### FilterBarRenderer

```kotlin
class FilterBarRenderer {
    
    @Composable
    fun Render(filters: List<FilterItem>, config: FilterBarConfig?) {
        val showClearButton = config?.showClearButton ?: true
        val scrollable = config?.scrollable ?: true
        
        Column {
            // Barra de filtros
            if (scrollable) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filters) { filter ->
                        FilterChip(
                            selected = false,
                            onClick = { /* Seleccionar */ },
                            label = { Text(filter.label) }
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filters.forEach { filter ->
                        FilterChip(
                            selected = false,
                            onClick = { /* Seleccionar */ },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }
            
            // Botón de limpiar
            if (showClearButton) {
                TextButton(
                    onClick = { /* Limpiar filtros */ }
                ) {
                    Text("Clear filters")
                }
            }
        }
    }
}
```

### FilterBarState

```kotlin
class FilterBarState {
    private val selections = mutableMapOf<String, String>()
    
    fun select(filter: String, value: String) {
        selections[filter] = value
    }
    
    fun getSelection(filter: String): String? {
        return selections[filter]
    }
    
    fun clear() {
        selections.clear()
    }
    
    fun hasActiveFilters(): Boolean {
        return selections.isNotEmpty()
    }
}
```

### FilterSelectionManager

```kotlin
class FilterSelectionManager(
    private val state: FilterBarState
) {
    fun select(filter: String, value: String) {
        state.select(filter, value)
    }
    
    fun deselect(filter: String) {
        // Deseleccionar filtro
    }
}
```

### FilterBarNotifier

```kotlin
class FilterBarNotifier {
    
    fun notifyChanged(filter: String, value: String) {
        // Notificar cambio de filtro
    }
    
    fun notifyCleared() {
        // Notificar limpieza de filtros
    }
}
```

## Integración con UI

```kotlin
@Composable
fun FilterBarScreen(
    viewModel: FilterBarViewModel = koinViewModel()
) {
    val filters by viewModel.filters.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppFilterBar.Render(filters, config)
}
```

## Manejo de errores

```kotlin
sealed class FilterBarException(message: String) : Exception(message) {
    class InvalidFilter(message: String) : FilterBarException(message)
    class InvalidSelection(message: String) : FilterBarException(message)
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

1. **Validación de filtro** — filtro válido
2. **Validación de selección** — selección válida
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppFilterBar`
2. Implementar `FilterBarRenderer`
3. Implementar `FilterBarState`
4. Implementar `FilterSelectionManager`
5. Implementar `FilterBarNotifier`
6. Tests unitarios
