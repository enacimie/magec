# Diseño: MiniAppPaginationBar

## Visión general

El MiniAppPaginationBar es el componente que gestiona las barras de paginación de las mini-apps. Proporciona paginación con números de página y controles.

## Responsabilidades

1. **Renderizar** barras de paginación definidas en YAML
2. **Gestionar** página actual
3. **Mostrar** números de página
4. **Notificar** cambios de página

## Arquitectura

```
MiniAppPaginationBar
├── PaginationBarRenderer (renderador de barras)
├── PaginationBarState (estado de barra)
├── PaginationManager (gestor de paginación)
└── PaginationBarNotifier (notificador de barras)
```

## Flujo de barra de paginación

```
1. MiniAppPaginationBar.render(config)
   └── PaginationBarRenderer.render(config)
       └── Mostrar barra
       └── Configurar controles
       └── Retornar PaginationBarView
   
2. MiniAppPaginationBar.goToPage(page)
   └── PaginationManager.goToPage(page)
       └── Establecer página
       └── Notificar cambio
```

## Componentes

### MiniAppPaginationBar

```kotlin
class MiniAppPaginationBar(
    private val renderer: PaginationBarRenderer,
    private val state: PaginationBarState,
    private val manager: PaginationManager,
    private val notifier: PaginationBarNotifier
) {
    /**
     * Renderiza una barra de paginación.
     */
    @Composable
    fun Render(config: PaginationBarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Va a una página específica.
     */
    fun goToPage(page: Int) {
        manager.goToPage(page)
        notifier.notifyChanged(page)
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
     * Verifica si puede ir a la página anterior.
     */
    fun canGoPrevious(): Boolean {
        return state.getCurrentPage() > 1
    }
    
    /**
     * Verifica si puede ir a la página siguiente.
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
            // Botón primera página
            if (showFirstLast) {
                IconButton(
                    onClick = { /* Ir a primera página */ },
                    enabled = currentPage > 1
                ) {
                    Icon(Icons.Default.FirstPage, "First page")
                }
            }
            
            // Botón anterior
            IconButton(
                onClick = { /* Ir a página anterior */ },
                enabled = currentPage > 1
            ) {
                Icon(Icons.Default.ChevronLeft, "Previous page")
            }
            
            // Números de página
            if (showPageNumbers) {
                repeat(totalPages) { index ->
                    val page = index + 1
                    TextButton(
                        onClick = { /* Ir a página */ }
                    ) {
                        Text(
                            text = page.toString(),
                            color = if (page == currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            
            // Botón siguiente
            IconButton(
                onClick = { /* Ir a página siguiente */ },
                enabled = currentPage < totalPages
            ) {
                Icon(Icons.Default.ChevronRight, "Next page")
            }
            
            // Botón última página
            if (showFirstLast) {
                IconButton(
                    onClick = { /* Ir a última página */ },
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
        // Notificar cambio de página
    }
}
```

## Integración con UI

```kotlin
@Composable
fun PaginationBarScreen(
    viewModel: PaginationBarViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppPaginationBar.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class PaginationBarException(message: String) : Exception(message) {
    class InvalidPage(message: String) : PaginationBarException(message)
    class InvalidTotalPages(message: String) : PaginationBarException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Navegación:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de página** — página válida
2. **Validación de total** — total válido
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppPaginationBar`
2. Implementar `PaginationBarRenderer`
3. Implementar `PaginationBarState`
4. Implementar `PaginationManager`
5. Implementar `PaginationBarNotifier`
6. Tests unitarios
