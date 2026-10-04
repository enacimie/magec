# Diseño: MiniAppPagination

## Visión general

El MiniAppPagination es el componente que gestiona la paginación de las mini-apps. Proporciona paginación con números de página, infinite scroll y carga bajo demanda.

## Responsabilidades

1. **Paginar** listas de mini-apps
2. **Gestionar** estado de paginación
3. **Cargar** páginas bajo demanda
4. **Manejar** errores de paginación

## Arquitectura

```
MiniAppPagination
├── PaginationEngine (motor de paginación)
├── PaginationState (estado de paginación)
├── PageLoader (cargador de páginas)
└── PaginationValidator (validador de paginación)
```

## Flujo de paginación

```
1. MiniAppPagination.loadNextPage()
   └── PaginationEngine.loadNext()
       └── Incrementar página actual
       └── Cargar nueva página
       └── Añadir a la lista
       └── Retornar Boolean
   
2. MiniAppPagination.goToPage(page)
   └── PaginationEngine.goTo(page)
       └── Validar página
       └── Cargar página específica
       └── Reemplazar lista
       └── Retornar Boolean
   
3. MiniAppPagination.reset()
   └── PaginationState.reset()
       └── Volver a página 1
       └── Limpiar lista
```

## Componentes

### MiniAppPagination

```kotlin
class MiniAppPagination(
    private val engine: PaginationEngine,
    private val state: PaginationState,
    private val loader: PageLoader,
    private val validator: PaginationValidator
) {
    /**
     * Carga la siguiente página.
     */
    suspend fun loadNextPage(): Boolean {
        return engine.loadNext()
    }
    
    /**
     * Va a una página específica.
     */
    suspend fun goToPage(page: Int): Boolean {
        return engine.goTo(page)
    }
    
    /**
     * Reinicia la paginación.
     */
    fun reset() {
        state.reset()
        loader.reset()
    }
    
    /**
     * Obtiene la página actual.
     */
    fun getCurrentPage(): Int {
        return state.getCurrentPage()
    }
    
    /**
     * Obtiene el total de páginas.
     */
    fun getTotalPages(): Int {
        return state.getTotalPages()
    }
    
    /**
     * Verifica si hay más páginas.
     */
    fun hasMorePages(): Boolean {
        return state.hasMorePages()
    }
    
    /**
     * Valida una página.
     */
    fun validate(page: Int): Boolean {
        return validator.validate(page)
    }
}
```

### PaginationEngine

```kotlin
class PaginationEngine(
    private val state: PaginationState,
    private val loader: PageLoader
) {
    suspend fun loadNext(): Boolean {
        if (!state.hasMorePages()) return false
        
        val nextPage = state.getCurrentPage() + 1
        val result = loader.loadPage(nextPage)
        
        state.setCurrentPage(nextPage)
        state.addItems(result.items)
        state.setHasMorePages(result.hasMore)
        
        return true
    }
    
    suspend fun goTo(page: Int): Boolean {
        if (page < 1) return false
        
        val result = loader.loadPage(page)
        
        state.setCurrentPage(page)
        state.setItems(result.items)
        state.setHasMorePages(result.hasMore)
        
        return true
    }
}

data class PageResult(
    val items: List<Any>,
    val hasMore: Boolean
)
```

### PaginationState

```kotlin
class PaginationState {
    private var currentPage = 1
    private var totalPages = 1
    private var hasMore = true
    private val items = mutableListOf<Any>()
    
    fun getCurrentPage(): Int {
        return currentPage
    }
    
    fun setCurrentPage(page: Int) {
        currentPage = page
    }
    
    fun getTotalPages(): Int {
        return totalPages
    }
    
    fun setTotalPages(pages: Int) {
        totalPages = pages
    }
    
    fun hasMorePages(): Boolean {
        return hasMore
    }
    
    fun setHasMorePages(hasMore: Boolean) {
        this.hasMore = hasMore
    }
    
    fun getItems(): List<Any> {
        return items.toList()
    }
    
    fun addItems(newItems: List<Any>) {
        items.addAll(newItems)
    }
    
    fun setItems(newItems: List<Any>) {
        items.clear()
        items.addAll(newItems)
    }
    
    fun reset() {
        currentPage = 1
        totalPages = 1
        hasMore = true
        items.clear()
    }
}
```

### PageLoader

```kotlin
class PageLoader(
    private val httpClient: HttpClient
) {
    suspend fun loadPage(page: Int): PageResult {
        return try {
            val response = httpClient.getJson<PaginatedResponse>(
                url = "$STORE_URL/items?page=$page"
            )
            
            PageResult(
                items = response.items,
                hasMore = response.hasMore
            )
        } catch (e: Exception) {
            PageResult(
                items = emptyList(),
                hasMore = false
            )
        }
    }
    
    fun reset() {
        // Resetear estado del cargador
    }
}

data class PaginatedResponse(
    val items: List<Any>,
    val hasMore: Boolean,
    val totalPages: Int
)
```

### PaginationValidator

```kotlin
class PaginationValidator {
    
    fun validate(page: Int): Boolean {
        return page > 0
    }
}
```

## Integración con UI

```kotlin
@Composable
fun PaginationScreen(
    viewModel: PaginationViewModel = koinViewModel()
) {
    val currentPage by viewModel.currentPage.collectAsState()
    val totalPages by viewModel.totalPages.collectAsState()
    val hasMorePages by viewModel.hasMorePages.collectAsState()
    
    Column {
        // Indicador de página
        Text(
            text = "Página $currentPage de $totalPages",
            style = MaterialTheme.typography.bodyMedium
        )
        
        // Controles de paginación
        Row {
            Button(
                onClick = { viewModel.goToPage(currentPage - 1) },
                enabled = currentPage > 1
            ) {
                Text("Previous")
            }
            
            Button(
                onClick = { viewModel.loadNextPage() },
                enabled = hasMorePages
            ) {
                Text("Next")
            }
        }
        
        // Infinite scroll
        LazyColumn {
            items(viewModel.items) { item ->
                ListItem(item = item)
            }
            
            if (hasMorePages) {
                item {
                    LoadingIndicator()
                }
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class PaginationException(message: String) : Exception(message) {
    class InvalidPage(message: String) : PaginationException(message)
    class LoadFailed(message: String) : PaginationException(message)
    class NetworkError(message: String) : PaginationException(message)
}
```

## Rendimiento

### Objetivos

- **Carga de página:** < 500ms
- **Navegación:** < 100ms
- **Validación:** < 1ms

### Optimizaciones

1. **Caché de páginas** — páginas en memoria
2. **Precarga** — cargar siguiente página antes
3. **Lazy loading** — cargar solo cuando se necesita

## Seguridad

1. **Validación de página** — página válida
2. **Límite de tamaño** — página < 10000
3. **Autorización** — verificar permisos de lectura

## Próximos pasos

1. Implementar `MiniAppPagination`
2. Implementar `PaginationEngine`
3. Implementar `PaginationState`
4. Implementar `PageLoader`
5. Implementar `PaginationValidator`
6. Tests unitarios
