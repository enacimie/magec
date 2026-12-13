# Design: MiniAppSearchBar

## Overview

The MiniAppSearchBar manages the search bars for mini-apps. It provides search with autocomplete, history and filters.

## Responsibilities

1. **Render** search bars defined in YAML
2. **Manage** text search
3. **Show** sugerencias search
4. **Notify** changes search

## Architecture

```
MiniAppSearchBar
├── SearchBarRenderer (bar renderer)
├── SearchBarState (bar state)
├── SearchSuggestionManager (sugerencia manager)
└── SearchBarNotifier (bar notifier)
```

## bar Flow search

```
1. MiniAppSearchBar.render(config)
   └── SearchBarRenderer.render(config)
       └── Show bar
       └── Configure sugerencias
       └── Return SearchBarView
   
2. MiniAppSearchBar.search(query)
   └── SearchBarState.search(query)
       └── Set query
       └── Notify change
   
3. MiniAppSearchBar.clear()
   └── SearchBarState.clear()
       └── Clear query
       └── Notify change
```

## Components

### MiniAppSearchBar

```kotlin
class MiniAppSearchBar(
    private val renderer: SearchBarRenderer,
    private val state: SearchBarState,
    private val suggestionManager: SearchSuggestionManager,
    private val notifier: SearchBarNotifier
) {
    /**
     * Renders a bar search.
     */
    @Composable
    fun Render(config: SearchBarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Sets the text search.
     */
    fun search(query: String) {
        state.search(query)
        notifier.notifyChanged(query)
    }
    
    /**
     * Clears search.
     */
    fun clear() {
        state.clear()
        notifier.notifyChanged("")
    }
    
    /**
     * Returns the text search.
     */
    fun getQuery(): String {
        return state.getQuery()
    }
    
    /**
     * Returns the sugerencias search.
     */
    fun getSuggestions(): List<String> {
        return suggestionManager.getSuggestions()
    }
}

data class SearchBarConfig(
    val placeholder: String = "Search...",
    val showSuggestions: Boolean = true,
    val debounceMs: Long = 300
)
```

### SearchBarRenderer

```kotlin
class SearchBarRenderer {
    
    @Composable
    fun Render(config: SearchBarConfig?) {
        val placeholder = config?.placeholder ?: "Search..."
        val showSuggestions = config?.showSuggestions ?: true
        val debounceMs = config?.debounceMs ?: 300
        
        var query by remember { mutableStateOf("") }
        var isSearching by remember { mutableStateOf(false) }
        
        Column {
            // Bar search
            OutlinedTextField(
                value = query,
                onValueChange = { newQuery ->
                    query = newQuery
                    // Debounce
                },
                placeholder = { Text(placeholder) },
                leadingIcon = {
                    Icon(Icons.Default.Search, "Search")
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" }
                        ) {
                            Icon(Icons.Default.Clear, "Clear")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            
            // Sugerencias
            if (showSuggestions && query.isNotEmpty()) {
                // Show sugerencias
            }
        }
    }
}
```

### SearchBarState

```kotlin
class SearchBarState {
    private var query = ""
    
    fun search(query: String) {
        this.query = query
    }
    
    fun getQuery(): String {
        return query
    }
    
    fun clear() {
        query = ""
    }
}
```

### SearchSuggestionManager

```kotlin
class SearchSuggestionManager {
    private val suggestions = mutableListOf<String>()
    
    fun getSuggestions(): List<String> {
        return suggestions.toList()
    }
    
    fun addSuggestion(suggestion: String) {
        suggestions.add(suggestion)
    }
    
    fun clearSuggestions() {
        suggestions.clear()
    }
}
```

### SearchBarNotifier

```kotlin
class SearchBarNotifier {
    
    fun notifyChanged(query: String) {
        // Notify change search
    }
}
```

## UI integration

```kotlin
@Composable
fun SearchBarScreen(
    viewModel: SearchBarViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val query by viewModel.query.collectAsState()
    
    MiniAppSearchBar.Render(config)
}
```

## Error handling

```kotlin
sealed class SearchBarException(message: String) : Exception(message) {
    class InvalidQuery(message: String) : SearchBarException(message)
    class SuggestionFailed(message: String) : SearchBarException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Search:** < 10ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **Debounce** - avoid excessive searches
3. **efficient notification** - notification optimized

## Security

1. **query validation** - query valid
2. **size limit** - query < 100 characters
3. **HTML escape** - avoid XSS in sugerencias

## Next steps

1. Implement `MiniAppSearchBar`
2. Implement `SearchBarRenderer`
3. Implement `SearchBarState`
4. Implement `SearchSuggestionManager`
5. Implement `SearchBarNotifier`
6. Tests unitarios
