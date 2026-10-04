# Diseño: MiniAppList

## Visión general

El MiniAppList es el componente que gestiona las listas de las mini-apps. Proporciona renderizado, filtrado, búsqueda y ordenación de listas definidas en YAML.

## Responsabilidades

1. **Renderizar** listas definidas en YAML
2. **Filtrar** elementos de la lista
3. **Buscar** elementos en la lista
4. **Ordenar** elementos de la lista

## Arquitectura

```
MiniAppList
├── ListRenderer (renderizador de listas)
├── ListFilter (filtrador de listas)
├── ListSearch (buscador de listas)
└── ListSorter (ordenador de listas)
```

## Flujo de lista

```
1. MiniAppList.render(screen)
   └── ListRenderer.render(screen)
       └── Obtener datos
       └── Aplicar filtros
       └── Aplicar búsqueda
       └── Aplicar ordenación
       └── Retornar lista
   
2. MiniAppList.filter(criteria)
   └── ListFilter.filter(criteria)
       └── Filtrar elementos
       └── Retornar lista filtrada
   
3. MiniAppList.search(query)
   └── ListSearch.search(query)
       └── Buscar elementos
       └── Retornar lista filtrada
   
4. MiniAppList.sort(field, order)
   └── ListSorter.sort(field, order)
       └── Ordenar elementos
       └── Retornar lista ordenada
```

## Componentes

### MiniAppList

```kotlin
class MiniAppList(
    private val renderer: ListRenderer,
    private val filter: ListFilter,
    private val search: ListSearch,
    private val sorter: ListSorter
) {
    /**
     * Renderiza una lista.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Filtra la lista.
     */
    fun filter(criteria: FilterCriteria): List<Any> {
        return filter.filter(criteria)
    }
    
    /**
     * Busca en la lista.
     */
    fun search(query: String): List<Any> {
        return search.search(query)
    }
    
    /**
     * Ordena la lista.
     */
    fun sort(field: String, order: SortOrder): List<Any> {
        return sorter.sort(field, order)
    }
}
```

### ListRenderer

```kotlin
class ListRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        val items = remember(screen) { getItems(screen) }
        
        LazyColumn {
            items(items) { item ->
                ListItem(
                    item = item,
                    screen = screen
                )
            }
        }
    }
    
    @Composable
    private fun ListItem(item: Any, screen: Screen) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = getFieldValue(item, screen.items?.title ?: ""),
                    style = MaterialTheme.typography.titleMedium
                )
                
                screen.items?.subtitle?.let { subtitle ->
                    Text(
                        text = getFieldValue(item, subtitle),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                
                screen.items?.trailing?.let { trailing ->
                    Text(
                        text = getFieldValue(item, trailing),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
    
    private fun getItems(screen: Screen): List<Any> {
        // Obtener datos de la lista
        return emptyList()
    }
    
    private fun getFieldValue(item: Any, field: String): String {
        // Obtener valor del campo
        return ""
    }
}
```

### ListFilter

```kotlin
class ListFilter {
    
    fun filter(criteria: FilterCriteria): List<Any> {
        // Filtrar elementos según criterios
        return emptyList()
    }
}

data class FilterCriteria(
    val field: String,
    val value: Any,
    val operator: FilterOperator = FilterOperator.EQUALS
)

enum class FilterOperator {
    EQUALS,
    NOT_EQUALS,
    GREATER_THAN,
    LESS_THAN,
    CONTAINS,
    STARTS_WITH,
    ENDS_WITH
}
```

### ListSearch

```kotlin
class ListSearch {
    
    fun search(query: String): List<Any> {
        // Buscar elementos según query
        return emptyList()
    }
}
```

### ListSorter

```kotlin
class ListSorter {
    
    fun sort(field: String, order: SortOrder): List<Any> {
        // Ordenar elementos según campo y orden
        return emptyList()
    }
}

enum class SortOrder {
    ASCENDING,
    DESCENDING
}
```

## Integración con UI

```kotlin
@Composable
fun ListScreen(
    viewModel: ListViewModel = koinViewModel()
) {
    val items by viewModel.items.collectAsState()
    val filterCriteria by viewModel.filterCriteria.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortField by viewModel.sortField.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    
    Column {
        // Barra de búsqueda
        SearchBar(
            query = searchQuery,
            onQueryChange = { viewModel.search(it) }
        )
        
        // Filtros
        FilterChips(
            criteria = filterCriteria,
            onCriteriaChange = { viewModel.filter(it) }
        )
        
        // Ordenación
        SortSelector(
            field = sortField,
            order = sortOrder,
            onSortChange = { field, order -> viewModel.sort(field, order) }
        )
        
        // Lista
        LazyColumn {
            items(items) { item ->
                ListItem(item = item)
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ListException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ListException(message)
    class FilterFailed(message: String) : ListException(message)
    class SearchFailed(message: String) : ListException(message)
    class SortFailed(message: String) : ListException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Filtrado:** < 10ms
- **Búsqueda:** < 10ms
- **Ordenación:** < 10ms

### Optimizaciones

1. **Caché de datos** — datos en memoria
2. **Lazy loading** — cargar solo elementos visibles
3. **Filtrado incremental** — filtrar solo cambios

## Seguridad

1. **Validación de datos** — datos válidos
2. **Límite de tamaño** — listas < 1000 elementos
3. **Escape de HTML** — evitar XSS

## Próximos pasos

1. Implementar `MiniAppList`
2. Implementar `ListRenderer`
3. Implementar `ListFilter`
4. Implementar `ListSearch`
5. Implementar `ListSorter`
6. Tests unitarios
