# Design: MiniAppPagination

## Overview

The MiniAppPagination component manages mini-app pagination. It provides pagination with page numbers, infinite scroll and on-demand loading.

## Responsibilities

1. **Paginate** mini-app lists
2. **Manage** state pagination
3. **Load** pages low demanda
4. **Handle** errors pagination

## Architecture

```
MiniAppPagination
├── PaginationEngine (motor pagination)
├── PaginationState (state pagination)
├── PageLoader (pages loader)
└── PaginationValidator (validator pagination)
```

## Flow pagination

```
1. MiniAppPagination.loadNextPage()
   └── PaginationEngine.loadNext()
       └── Incrementar page current
       └── Load new page
       └── Add to the list
       └── Return Boolean
   
2. MiniAppPagination.goToPage(page)
   └── PaginationEngine.goTo(page)
       └── Validate page
       └── Load page specific
       └── Reemplazar list
       └── Return Boolean
   
3. MiniAppPagination.reset()
   └── PaginationState.reset()
       └── Volver to page 1
       └── Clear list
```

## Components

### MiniAppPagination

```kotlin
class MiniAppPagination(
    private val engine: PaginationEngine,
    private val state: PaginationState,
    private val loader: PageLoader,
    private val validator: PaginationValidator
) {
    /**
     * Loads the next page.
     */
    suspend fun loadNextPage(): Boolean {
        return engine.loadNext()
    }
    
    /**
     * Va to a page specific.
     */
    suspend fun goToPage(page: Int): Boolean {
        return engine.goTo(page)
    }
    
    /**
     * Reinicia pagination.
     */
    fun reset() {
        state.reset()
        loader.reset()
    }
    
    /**
     * Returns the page current.
     */
    fun getCurrentPage(): Int {
        return state.getCurrentPage()
    }
    
    /**
     * Returns the pages total.
     */
    fun getTotalPages(): Int {
        return state.getTotalPages()
    }
    
    /**
     * Checks if there is more pages.
     */
    fun hasMorePages(): Boolean {
        return state.hasMorePages()
    }
    
    /**
     * Validates a page.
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
        // Resetear loader state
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

## UI integration

```kotlin
@Composable
fun PaginationScreen(
    viewModel: PaginationViewModel = koinViewModel()
) {
    val currentPage by viewModel.currentPage.collectAsState()
    val totalPages by viewModel.totalPages.collectAsState()
    val hasMorePages by viewModel.hasMorePages.collectAsState()
    
    Column {
        // Indicator page
        Text(
            text = "Page $currentPage of $totalPages",
            style = MaterialTheme.typography.bodyMedium
        )
        
        // Controls pagination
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

## Error handling

```kotlin
sealed class PaginationException(message: String) : Exception(message) {
    class InvalidPage(message: String) : PaginationException(message)
    class LoadFailed(message: String) : PaginationException(message)
    class NetworkError(message: String) : PaginationException(message)
}
```

## Performance

### Objetivos

- **Page load:** < 500ms
- **Navigation:** < 100ms
- **Validation:** < 1ms

### Optimizations

1. **pages cache** - pages in memory
2. **Precarga** - load next page before
3. **lazy loading** - load only when to needs

## Security

1. **Validation page** - page valid
2. **size limit** - page < 10000
3. **Authorization** - check read permissions

## Next steps

1. Implement `MiniAppPagination`
2. Implement `PaginationEngine`
3. Implement `PaginationState`
4. Implement `PageLoader`
5. Implement `PaginationValidator`
6. Tests unitarios
