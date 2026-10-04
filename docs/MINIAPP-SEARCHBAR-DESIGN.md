# Diseño: MiniAppSearchBar

## Visión general

El MiniAppSearchBar es el componente que gestiona las barras de búsqueda de las mini-apps. Proporciona búsqueda con autocompletado, historial y filtros.

## Responsabilidades

1. **Renderizar** barras de búsqueda definidas en YAML
2. **Gestionar** texto de búsqueda
3. **Mostrar** sugerencias de búsqueda
4. **Notificar** cambios de búsqueda

## Arquitectura

```
MiniAppSearchBar
├── SearchBarRenderer (renderizador de barras)
├── SearchBarState (estado de barra)
├── SearchSuggestionManager (gestor de sugerencias)
└── SearchBarNotifier (notificador de barras)
```

## Flujo de barra de búsqueda

```
1. MiniAppSearchBar.render(config)
   └── SearchBarRenderer.render(config)
       └── Mostrar barra
       └── Configurar sugerencias
       └── Retornar SearchBarView
   
2. MiniAppSearchBar.search(query)
   └── SearchBarState.search(query)
       └── Establecer query
       └── Notificar cambio
   
3. MiniAppSearchBar.clear()
   └── SearchBarState.clear()
       └── Limpiar query
       └── Notificar cambio
```

## Componentes

### MiniAppSearchBar

```kotlin
class MiniAppSearchBar(
    private val renderer: SearchBarRenderer,
    private val state: SearchBarState,
    private val suggestionManager: SearchSuggestionManager,
    private val notifier: SearchBarNotifier
) {
    /**
     * Renderiza una barra de búsqueda.
     */
    @Composable
    fun Render(config: SearchBarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Establece el texto de búsqueda.
     */
    fun search(query: String) {
        state.search(query)
        notifier.notifyChanged(query)
    }
    
    /**
     * Limpia la búsqueda.
     */
    fun clear() {
        state.clear()
        notifier.notifyChanged("")
    }
    
    /**
     * Obtiene el texto de búsqueda.
     */
    fun getQuery(): String {
        return state.getQuery()
    }
    
    /**
     * Obtiene las sugerencias de búsqueda.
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
            // Barra de búsqueda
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
                // Mostrar sugerencias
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
        // Notificar cambio de búsqueda
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class SearchBarException(message: String) : Exception(message) {
    class InvalidQuery(message: String) : SearchBarException(message)
    class SuggestionFailed(message: String) : SearchBarException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Búsqueda:** < 10ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Debounce** — evitar búsquedas excesivas
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de query** — query válido
2. **Límite de tamaño** — query < 100 caracteres
3. **Escape de HTML** — evitar XSS en sugerencias

## Próximos pasos

1. Implementar `MiniAppSearchBar`
2. Implementar `SearchBarRenderer`
3. Implementar `SearchBarState`
4. Implementar `SearchSuggestionManager`
5. Implementar `SearchBarNotifier`
6. Tests unitarios
