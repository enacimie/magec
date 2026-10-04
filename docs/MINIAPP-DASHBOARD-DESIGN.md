# Diseño: MiniAppDashboard

## Visión general

El MiniAppDashboard es el componente que gestiona los dashboards de las mini-apps. Proporciona renderizado de widgets como estadísticas, gráficos y listas.

## Responsabilidades

1. **Renderizar** dashboards definidos en YAML
2. **Mostrar** widgets (stats, charts, lists)
3. **Gestionar** datos de widgets
4. **Actualizar** datos en tiempo real

## Arquitectura

```
MiniAppDashboard
├── DashboardRenderer (renderizador de dashboards)
├── WidgetRenderer (renderizador de widgets)
├── DataProvider (proveedor de datos)
└── RefreshManager (gestor de actualización)
```

## Flujo de dashboard

```
1. MiniAppDashboard.render(screen)
   └── DashboardRenderer.render(screen)
       └── Obtener widgets
       └── Renderizar cada widget
       └── Retornar DashboardView
   
2. MiniAppDashboard.refresh()
   └── RefreshManager.refresh()
       └── Actualizar datos de widgets
       └── Re-renderizar dashboard
```

## Componentes

### MiniAppDashboard

```kotlin
class MiniAppDashboard(
    private val renderer: DashboardRenderer,
    private val widgetRenderer: WidgetRenderer,
    private val dataProvider: DataProvider,
    private val refreshManager: RefreshManager
) {
    /**
     * Renderiza un dashboard.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Actualiza el dashboard.
     */
    fun refresh() {
        refreshManager.refresh()
    }
    
    /**
     * Obtiene los datos de un widget.
     */
    fun getWidgetData(widget: Widget): Any? {
        return dataProvider.getData(widget)
    }
}
```

### DashboardRenderer

```kotlin
class DashboardRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        LazyColumn {
            items(screen.widgets) { widget ->
                when (widget.type) {
                    WidgetType.STAT -> StatWidget(widget)
                    WidgetType.CHART -> ChartWidget(widget)
                    WidgetType.LIST -> ListWidget(widget)
                }
            }
        }
    }
    
    @Composable
    private fun StatWidget(widget: Widget) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = widget.label ?: "",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "0", // Valor del widget
                    style = MaterialTheme.typography.headlineLarge
                )
            }
        }
    }
    
    @Composable
    private fun ChartWidget(widget: Widget) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = widget.label ?: "",
                    style = MaterialTheme.typography.titleMedium
                )
                // Renderizar gráfico
            }
        }
    }
    
    @Composable
    private fun ListWidget(widget: Widget) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = widget.label ?: "",
                    style = MaterialTheme.typography.titleMedium
                )
                // Renderizar lista
            }
        }
    }
}
```

### WidgetRenderer

```kotlin
class WidgetRenderer {
    
    @Composable
    fun Render(widget: Widget) {
        when (widget.type) {
            WidgetType.STAT -> StatWidget(widget)
            WidgetType.CHART -> ChartWidget(widget)
            WidgetType.LIST -> ListWidget(widget)
        }
    }
}
```

### DataProvider

```kotlin
class DataProvider(
    private val httpClient: HttpClient
) {
    fun getData(widget: Widget): Any? {
        return when (widget.type) {
            WidgetType.STAT -> getStatData(widget)
            WidgetType.CHART -> getChartData(widget)
            WidgetType.LIST -> getListData(widget)
        }
    }
    
    private fun getStatData(widget: Widget): Any? {
        // Obtener datos de estadística
        return null
    }
    
    private fun getChartData(widget: Widget): Any? {
        // Obtener datos de gráfico
        return null
    }
    
    private fun getListData(widget: Widget): Any? {
        // Obtener datos de lista
        return null
    }
}
```

### RefreshManager

```kotlin
class RefreshManager(
    private val dataProvider: DataProvider
) {
    fun refresh() {
        // Actualizar datos de todos los widgets
    }
}
```

## Integración con UI

```kotlin
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = koinViewModel()
) {
    val widgets by viewModel.widgets.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    if (isLoading) {
        LoadingScreen()
    } else {
        LazyColumn {
            items(widgets) { widget ->
                WidgetCard(widget = widget)
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class DashboardException(message: String) : Exception(message) {
    class RenderFailed(message: String) : DashboardException(message)
    class DataLoadFailed(message: String) : DashboardException(message)
    class RefreshFailed(message: String) : DashboardException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Carga de datos:** < 200ms
- **Actualización:** < 100ms

### Optimizaciones

1. **Caché de datos** — datos en memoria
2. **Lazy loading** — cargar solo widgets visibles
3. **Actualización incremental** — actualizar solo cambios

## Seguridad

1. **Validación de datos** — datos válidos
2. **Autorización** — verificar permisos de lectura
3. **Límite de tamaño** — datos < 1MB

## Próximos pasos

1. Implementar `MiniAppDashboard`
2. Implementar `DashboardRenderer`
3. Implementar `WidgetRenderer`
4. Implementar `DataProvider`
5. Implementar `RefreshManager`
6. Tests unitarios
