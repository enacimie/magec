# Design: MiniAppPaginationBar

## Overview

The MiniAppPaginationBar component manages mini-app pagination bars. It provides pagination with page numbers and controls.

## Responsibilities

1. **Render** bars pagination defined in YAML
2. **Manage** page current
3. **Show** page numbers
4. **Notify** changes page

## Architecture

```
MiniAppPaginationBar
├── PaginationBarRenderer (bar renderer)
├── PaginationBarState (bar state)
├── PaginationManager (manager pagination)
└── PaginationBarNotifier (bar notifier)
```

## bar Flow pagination

```
1. MiniAppPaginationBar.render(config)
   └── PaginationBarRenderer.render(config)
       └── Show bar
       └── Configure controls
       └── Return PaginationBarView
   
2. MiniAppPaginationBar.goToPage(page)
   └── PaginationManager.goToPage(page)
       └── Set page
       └── Notify change
```

## Components

### MiniAppPaginationBar

```kotlin
class MiniAppPaginationBar(
    private val renderer: PaginationBarRenderer,
    private val state: PaginationBarState,
    private val manager: PaginationManager,
    private val notifier: PaginationBarNotifier
) {
    /**
     * Renders a bar pagination.
     */
    @Composable
    fun Render(config: PaginationBarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Va to a page specific.
     */
    fun goToPage(page: Int) {
        manager.goToPage(page)
        notifier.notifyChanged(page)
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
     * Checks if it can ir to the page previous.
     */
    fun canGoPrevious(): Boolean {
        return state.getCurrentPage() > 1
    }
    
    /**
     * Checks if it can ir to the page next.
     */
    fun canGoNext(): Boolean {
        return state.getCurrentPage() < state.getTotalPages()
    }
}

data class PaginationBarConfig(
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val showPageNumbers: Boolean = true,
    val showFirstLast: Boolean = true
}
```

### PaginationBarRenderer

```kotlin
class PaginationBarRenderer {
    
    @Composable
    fun Render(config: PaginationBarConfig?) {
        val currentPage = config?.currentPage ?: 1
        val totalPages = config?.totalPages ?: 1
        val showPageNumbers = config?.showPageNumbers ?: true
        val showFirstLast = config?.showFirstLast ?: true
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Button first page
            if (showFirstLast) {
                IconButton(
                    onClick = { /* Ir to first page */ },
                    enabled = currentPage > 1
                ) {
                    Icon(Icons.Default.FirstPage, "First page")
                }
            }
            
            // Button previous
            IconButton(
                onClick = { /* Ir to page previous */ },
                enabled = currentPage > 1
            ) {
                Icon(Icons.Default.ChevronLeft, "Previous page")
            }
            
            // Page numbers
            if (showPageNumbers) {
                repeat(totalPages) { index ->
                    val page = index + 1
                    TextButton(
                        onClick = { /* Ir to page */ }
                    ) {
                        Text(
                            text = page.toString(),
                            color = if (page == currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            
            // Button next
            IconButton(
                onClick = { /* Ir to page next */ },
                enabled = currentPage < totalPages
            ) {
                Icon(Icons.Default.ChevronRight, "Next page")
            }
            
            // Button last page
            if (showFirstLast) {
                IconButton(
                    onClick = { /* Ir to last page */ },
                    enabled = currentPage < totalPages
                ) {
                    Icon(Icons.Default.LastPage, "Last page")
                }
            }
        }
    }
}
```

### PaginationBarState

```kotlin
class PaginationBarState {
    private var currentPage = 1
    private var totalPages = 1
    
    fun setCurrentPage(page: Int) {
        currentPage = page
    }
    
    fun getCurrentPage(): Int {
        return currentPage
    }
    
    fun setTotalPages(pages: Int) {
        totalPages = pages
    }
    
    fun getTotalPages(): Int {
        return totalPages
    }
}
```

### PaginationManager

```kotlin
class PaginationManager(
    private val state: PaginationBarState
) {
    fun goToPage(page: Int) {
        if (page in 1..state.getTotalPages()) {
            state.setCurrentPage(page)
        }
    }
    
    fun nextPage() {
        goToPage(state.getCurrentPage() + 1)
    }
    
    fun previousPage() {
        goToPage(state.getCurrentPage() - 1)
    }
    
    fun firstPage() {
        goToPage(1)
    }
    
    fun lastPage() {
        goToPage(state.getTotalPages())
    }
}
```

### PaginationBarNotifier

```kotlin
class PaginationBarNotifier {
    
    fun notifyChanged(page: Int) {
        // Notify change page
    }
}
```

## UI integration

```kotlin
@Composable
fun PaginationBarScreen(
    viewModel: PaginationBarViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppPaginationBar.Render(config)
}
```

## Error handling

```kotlin
sealed class PaginationBarException(message: String) : Exception(message) {
    class InvalidPage(message: String) : PaginationBarException(message)
    class InvalidTotalPages(message: String) : PaginationBarException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Navigation:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **Validation page** - page valid
2. **total validation** - total valid
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppPaginationBar`
2. Implement `PaginationBarRenderer`
3. Implement `PaginationBarState`
4. Implement `PaginationManager`
5. Implement `PaginationBarNotifier`
6. Tests unitarios
