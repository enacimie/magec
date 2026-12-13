# Design: MiniAppList

## Overview

The MiniAppList manages the lists for mini-apps. It provides rendered, filtering, search and lists sorting defined in YAML.

## Responsibilities

1. **Render** lists defined in YAML
2. **Filter** the list elements
3. **Search** elements in the list
4. **Sort** the list elements

## Architecture

```
MiniAppList
├── ListRenderer (list renderer)
├── ListFilter (lists filteringr)
├── ListSearch (lists searcher)
└── ListSorter (lists ordenador)
```

## list Flow

```
1. MiniAppList.render(screen)
   └── ListRenderer.render(screen)
       └── Get data
       └── Apply filters
       └── Apply search
       └── Apply sorting
       └── Return list
   
2. MiniAppList.filter(criteria)
   └── ListFilter.filter(criteria)
       └── Filter elements
       └── Return list filtrada
   
3. MiniAppList.search(query)
   └── ListSearch.search(query)
       └── Search elements
       └── Return list filtrada
   
4. MiniAppList.sort(field, order)
   └── ListSorter.sort(field, order)
       └── Sort elements
       └── Return list ordenada
```

## Components

### MiniAppList

```kotlin
class MiniAppList(
    private val renderer: ListRenderer,
    private val filter: ListFilter,
    private val search: ListSearch,
    private val sorter: ListSorter
) {
    /**
     * Renders a list.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Filters the list.
     */
    fun filter(criteria: FilterCriteria): List<Any> {
        return filter.filter(criteria)
    }
    
    /**
     * Searches in the list.
     */
    fun search(query: String): List<Any> {
        return search.search(query)
    }
    
    /**
     * Sorts the list.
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
        // Get the list data
        return emptyList()
    }
    
    private fun getFieldValue(item: Any, field: String): String {
        // Get field value
        return ""
    }
}
```

### ListFilter

```kotlin
class ListFilter {
    
    fun filter(criteria: FilterCriteria): List<Any> {
        // Filter elements per criterios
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
        // Search elements per query
        return emptyList()
    }
}
```

### ListSorter

```kotlin
class ListSorter {
    
    fun sort(field: String, order: SortOrder): List<Any> {
        // Sort elements per field and order
        return emptyList()
    }
}

enum class SortOrder {
    ASCENDING,
    DESCENDING
}
```

## UI integration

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
        // Bar search
        SearchBar(
            query = searchQuery,
            onQueryChange = { viewModel.search(it) }
        )
        
        // Filters
        FilterChips(
            criteria = filterCriteria,
            onCriteriaChange = { viewModel.filter(it) }
        )
        
        // Sorting
        SortSelector(
            field = sortField,
            order = sortOrder,
            onSortChange = { field, order -> viewModel.sort(field, order) }
        )
        
        // List
        LazyColumn {
            items(items) { item ->
                ListItem(item = item)
            }
        }
    }
}
```

## Error handling

```kotlin
sealed class ListException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ListException(message)
    class FilterFailed(message: String) : ListException(message)
    class SearchFailed(message: String) : ListException(message)
    class SortFailed(message: String) : ListException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Filtrado:** < 10ms
- **Search:** < 10ms
- **Sorting:** < 10ms

### Optimizations

1. **Cache data** - data in memory
2. **lazy loading** - load only elements visibles
3. **incremental filtering** - filter only changes

## Security

1. **Validation data** - data valid
2. **size limit** - lists < 1000 elements
3. **HTML escape** - avoid XSS

## Next steps

1. Implement `MiniAppList`
2. Implement `ListRenderer`
3. Implement `ListFilter`
4. Implement `ListSearch`
5. Implement `ListSorter`
6. Tests unitarios
