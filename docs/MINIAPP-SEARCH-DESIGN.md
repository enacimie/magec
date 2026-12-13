# Design: MiniAppSearch

## Overview

The MiniAppSearch component manages mini-app search. It provides real-time search with debounce and instant results.

## Responsibilities

1. **Search** in lists of mini-apps
2. **Filter** results per query
3. **Sort** results for relevancia
4. **Manage** state search

## Architecture

```
MiniAppSearch
├── SearchEngine (motor search)
├── SearchState (state search)
├── SearchResultProvider (results proveedor)
└── SearchDebouncer (debouncer search)
```

## Search flow

```
1. MiniAppSearch.search(query)
   └── SearchDebouncer.debounce(query)
       └── SearchEngine.search(query)
           └── Filter results
           └── Sort for relevancia
           └── Return SearchResult
   
2. MiniAppSearch.clear()
   └── SearchState.clear()
       └── Clear query
       └── Clear results
```

## Components

### MiniAppSearch

```kotlin
class MiniAppSearch(
    private val engine: SearchEngine,
    private val state: SearchState,
    private val resultProvider: SearchResultProvider,
    private val debouncer: SearchDebouncer
) {
    /**
     * Searches per a query.
     */
    fun search(query: String) {
        debouncer.debounce(query) { debouncedQuery ->
            engine.search(debouncedQuery)
        }
    }
    
    /**
     * Clears search.
     */
    fun clear() {
        state.clear()
        resultProvider.clear()
    }
    
    /**
     * Returns the results search.
     */
    fun getResults(): List<Any> {
        return resultProvider.getResults()
    }
    
    /**
     * Returns the query current.
     */
    fun getQuery(): String {
        return state.getQuery()
    }
}
```

### SearchEngine

```kotlin
class SearchEngine {
    
    fun search(query: String): List<Any> {
        // Search in the list
        return emptyList()
    }
}
```

### SearchState

```kotlin
class SearchState {
    private var query = ""
    private var results = mutableListOf<Any>()
    
    fun setQuery(query: String) {
        this.query = query
    }
    
    fun getQuery(): String {
        return query
    }
    
    fun setResults(results: List<Any>) {
        this.results = results.toMutableList()
    }
    
    fun getResults(): List<Any> {
        return results.toList()
    }
    
    fun clear() {
        query = ""
        results.clear()
    }
}
```

### SearchResultProvider

```kotlin
class SearchResultProvider {
    private var results = mutableListOf<Any>()
    
    fun setResults(results: List<Any>) {
        this.results = results.toMutableList()
    }
    
    fun getResults(): List<Any> {
        return results.toList()
    }
    
    fun clear() {
        results.clear()
    }
}
```

### SearchDebouncer

```kotlin
class SearchDebouncer(
    private val delayMs: Long = 300
) {
    private var job: Job? = null
    
    fun debounce(query: String, action: (String) -> Unit) {
        job?.cancel()
        job = CoroutineScope(Dispatchers.Main).launch {
            delay(delayMs)
            action(query)
        }
    }
    
    fun cancel() {
        job?.cancel()
    }
}
```

## UI integration

```kotlin
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = koinViewModel()
) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    
    Column {
        SearchBar(
            query = query,
            onQueryChange = { viewModel.search(it) }
        )
        
        LazyColumn {
            items(results) { result ->
                SearchResultItem(result = result)
            }
        }
    }
}
```

## Error handling

```kotlin
sealed class SearchException(message: String) : Exception(message) {
    class SearchFailed(message: String) : SearchException(message)
    class InvalidQuery(message: String) : SearchException(message)
    class Timeout(message: String) : SearchException(message)
}
```

## Performance

### Objetivos

- **Search:** < 10ms
- **Debounce:** 300ms
- **Results:** < 50ms

### Optimizations

1. **Debounce** - avoid excessive searches
2. **results cache** - results in memory
3. **incremental search** - search only changes

## Security

1. **query validation** - query valid
2. **size limit** - query < 100 characters
3. **HTML escape** - avoid XSS

## Next steps

1. Implement `MiniAppSearch`
2. Implement `SearchEngine`
3. Implement `SearchState`
4. Implement `SearchResultProvider`
5. Implement `SearchDebouncer`
6. Tests unitarios
