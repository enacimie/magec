# Diseño: MiniAppSearch

## Visión general

El MiniAppSearch es el componente que gestiona la búsqueda de las mini-apps. Proporciona búsqueda en tiempo real con debounce y resultados instantáneos.

## Responsabilidades

1. **Buscar** en listas de mini-apps
2. **Filtrar** resultados según query
3. **Ordenar** resultados por relevancia
4. **Gestionar** estado de búsqueda

## Arquitectura

```
MiniAppSearch
├── SearchEngine (motor de búsqueda)
├── SearchState (estado de búsqueda)
├── SearchResultProvider (proveedor de resultados)
└── SearchDebouncer (debouncer de búsqueda)
```

## Flujo de búsqueda

```
1. MiniAppSearch.search(query)
   └── SearchDebouncer.debounce(query)
       └── SearchEngine.search(query)
           └── Filtrar resultados
           └── Ordenar por relevancia
           └── Retornar SearchResult
   
2. MiniAppSearch.clear()
   └── SearchState.clear()
       └── Limpiar query
       └── Limpiar resultados
```

## Componentes

### MiniAppSearch

```kotlin
class MiniAppSearch(
    private val engine: SearchEngine,
    private val state: SearchState,
    private val resultProvider: SearchResultProvider,
    private val debouncer: SearchDebouncer
) {
    /**
     * Busca según un query.
     */
    fun search(query: String) {
        debouncer.debounce(query) { debouncedQuery ->
            engine.search(debouncedQuery)
        }
    }
    
    /**
     * Limpia la búsqueda.
     */
    fun clear() {
        state.clear()
        resultProvider.clear()
    }
    
    /**
     * Obtiene los resultados de búsqueda.
     */
    fun getResults(): List<Any> {
        return resultProvider.getResults()
    }
    
    /**
     * Obtiene el query actual.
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
        // Buscar en la lista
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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class SearchException(message: String) : Exception(message) {
    class SearchFailed(message: String) : SearchException(message)
    class InvalidQuery(message: String) : SearchException(message)
    class Timeout(message: String) : SearchException(message)
}
```

## Rendimiento

### Objetivos

- **Búsqueda:** < 10ms
- **Debounce:** 300ms
- **Resultados:** < 50ms

### Optimizaciones

1. **Debounce** — evitar búsquedas excesivas
2. **Caché de resultados** — resultados en memoria
3. **Búsqueda incremental** — buscar solo cambios

## Seguridad

1. **Validación de query** — query válido
2. **Límite de tamaño** — query < 100 caracteres
3. **Escape de HTML** — evitar XSS

## Próximos pasos

1. Implementar `MiniAppSearch`
2. Implementar `SearchEngine`
3. Implementar `SearchState`
4. Implementar `SearchResultProvider`
5. Implementar `SearchDebouncer`
6. Tests unitarios
