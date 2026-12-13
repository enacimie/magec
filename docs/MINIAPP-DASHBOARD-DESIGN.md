# Design: MiniAppDashboard

## Overview

The MiniAppDashboard manages the dashboards for mini-apps. It provides widgets rendered as stats, charts and lists.

## Responsibilities

1. **Render** dashboards defined in YAML
2. **Show** widgets (stats, charts, lists)
3. **Manage** widgets data
4. **Update** data in real time

## Architecture

```
MiniAppDashboard
├── DashboardRenderer (dashboard renderer)
├── WidgetRenderer (widget renderer)
├── DataProvider (proveedor data)
└── RefreshManager (update manager)
```

## dashboard Flow

```
1. MiniAppDashboard.render(screen)
   └── DashboardRenderer.render(screen)
       └── Get widgets
       └── Render each widget
       └── Return DashboardView
   
2. MiniAppDashboard.refresh()
   └── RefreshManager.refresh()
       └── Update widgets data
       └── Re-renderizar dashboard
```

## Components

### MiniAppDashboard

```kotlin
class MiniAppDashboard(
    private val renderer: DashboardRenderer,
    private val widgetRenderer: WidgetRenderer,
    private val dataProvider: DataProvider,
    private val refreshManager: RefreshManager
) {
    /**
     * Renders a dashboard.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Updates the dashboard.
     */
    fun refresh() {
        refreshManager.refresh()
    }
    
    /**
     * Returns a widget data.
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
                    text = "0",  // widget Value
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
                // Render chart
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
                // Render list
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
        // Get stat data
        return null
    }
    
    private fun getChartData(widget: Widget): Any? {
        // Get chart data
        return null
    }
    
    private fun getListData(widget: Widget): Any? {
        // Get list data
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
        // Update all data the widgets
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class DashboardException(message: String) : Exception(message) {
    class RenderFailed(message: String) : DashboardException(message)
    class DataLoadFailed(message: String) : DashboardException(message)
    class RefreshFailed(message: String) : DashboardException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Data load:** < 200ms
- **Update:** < 100ms

### Optimizations

1. **Cache data** - data in memory
2. **lazy loading** - load only visible widgets
3. **incremental update** - update only changes

## Security

1. **Validation data** - data valid
2. **Authorization** - check read permissions
3. **size limit** - data < 1MB

## Next steps

1. Implement `MiniAppDashboard`
2. Implement `DashboardRenderer`
3. Implement `WidgetRenderer`
4. Implement `DataProvider`
5. Implement `RefreshManager`
6. Tests unitarios
