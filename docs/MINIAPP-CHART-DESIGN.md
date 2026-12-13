# Design: MiniAppChart

## Overview

The MiniAppChart manages the charts for mini-apps. It provides charts bars rendered, lines, pie and area.

## Responsibilities

1. **Render** charts defined in YAML
2. **Load** charts data
3. **Manage** interaction with charts
4. **Update** data in real time

## Architecture

```
MiniAppChart
├── ChartRenderer (chart renderer)
├── ChartDataProvider (proveedor data)
├── ChartInteractionManager (interaction manager)
└── ChartThemeManager (manager theme)
```

## chart Flow

```
1. MiniAppChart.render(widget)
   └── ChartRenderer.render(widget)
       └── Get data
       └── Render chart
       └── Return ChartView
   
2. MiniAppChart.refresh()
   └── ChartDataProvider.refresh()
       └── Update data
       └── Re-renderizar chart
```

## Components

### MiniAppChart

```kotlin
class MiniAppChart(
    private val renderer: ChartRenderer,
    private val dataProvider: ChartDataProvider,
    private val interactionManager: ChartInteractionManager,
    private val themeManager: ChartThemeManager
) {
    /**
     * Renders a chart.
     */
    @Composable
    fun Render(widget: Widget) {
        renderer.Render(widget)
    }
    
    /**
     * Updates the chart.
     */
    fun refresh() {
        dataProvider.refresh()
    }
    
    /**
     * Returns the chart data.
     */
    fun getData(widget: Widget): ChartData? {
        return dataProvider.getData(widget)
    }
}
```

### ChartRenderer

```kotlin
class ChartRenderer {
    
    @Composable
    fun Render(widget: Widget) {
        when (widget.kind) {
            WidgetKind.BAR -> BarChart(widget)
            WidgetKind.LINE -> LineChart(widget)
            WidgetKind.PIE -> PieChart(widget)
            WidgetKind.AREA -> AreaChart(widget)
        }
    }
    
    @Composable
    private fun BarChart(widget: Widget) {
        Column {
            Text(
                text = widget.label ?: "",
                style = MaterialTheme.typography.titleMedium
            )
            
            // Render bars chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Bar chart implementation
            }
        }
    }
    
    @Composable
    private fun LineChart(widget: Widget) {
        Column {
            Text(
                text = widget.label ?: "",
                style = MaterialTheme.typography.titleMedium
            )
            
            // Render lines chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Line chart implementation
            }
        }
    }
    
    @Composable
    private fun PieChart(widget: Widget) {
        Column {
            Text(
                text = widget.label ?: "",
                style = MaterialTheme.typography.titleMedium
            )
            
            // Render pie chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Pie chart implementation
            }
        }
    }
    
    @Composable
    private fun AreaChart(widget: Widget) {
        Column {
            Text(
                text = widget.label ?: "",
                style = MaterialTheme.typography.titleMedium
            )
            
            // Render area chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Area chart implementation
            }
        }
    }
}
```

### ChartDataProvider

```kotlin
class ChartDataProvider(
    private val httpClient: HttpClient
) {
    fun getData(widget: Widget): ChartData? {
        return when (widget.type) {
            WidgetType.STAT -> getStatData(widget)
            WidgetType.CHART -> getChartData(widget)
            WidgetType.LIST -> getListData(widget)
        }
    }
    
    fun refresh() {
        // Update data
    }
    
    private fun getStatData(widget: Widget): ChartData? {
        // Get stat data
        return null
    }
    
    private fun getChartData(widget: Widget): ChartData? {
        // Get chart data
        return null
    }
    
    private fun getListData(widget: Widget): ChartData? {
        // Get list data
        return null
    }
}

data class ChartData(
    val labels: List<String>,
    val values: List<Double>,
    val series: List<ChartSeries>
)

data class ChartSeries(
    val name: String,
    val values: List<Double>,
    val color: String
)
```

### ChartInteractionManager

```kotlin
class ChartInteractionManager {
    
    fun onChartClick(dataPoint: ChartDataPoint) {
        // Handle click in chart
    }
    
    fun onChartLongPress(dataPoint: ChartDataPoint) {
        // Handle press long in chart
    }
    
    fun onChartSwipe(direction: SwipeDirection) {
        // Handle deslizamiento in chart
    }
}

data class ChartDataPoint(
    val label: String,
    val value: Double,
    val series: String
)

enum class SwipeDirection {
    LEFT,
    RIGHT,
    UP,
    DOWN
}
```

### ChartThemeManager

```kotlin
class ChartThemeManager {
    
    fun getChartColors(): List<Color> {
        return listOf(
            Color(0xFF2563EB),
            Color(0xFF7C3AED),
            Color(0xFF059669),
            Color(0xFFD97706),
            Color(0xFFDC2626)
        )
    }
    
    fun getBackgroundColor(): Color {
        return Color.White
    }
    
    fun getTextColor(): Color {
        return Color.Black
    }
}
```

## UI integration

```kotlin
@Composable
fun ChartScreen(
    viewModel: ChartViewModel = koinViewModel()
) {
    val charts by viewModel.charts.collectAsState()
    
    LazyColumn {
        items(charts, key = { it.label }) { chart ->
            ChartCard(chart = chart)
        }
    }
}
```

## Error handling

```kotlin
sealed class ChartException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ChartException(message)
    class DataLoadFailed(message: String) : ChartException(message)
    class InvalidChartType(message: String) : ChartException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Data load:** < 200ms
- **Interaction:** < 16ms

### Optimizations

1. **Cache data** - data in memory
2. **incremental rendering** - render only changes
3. **efficient interaction** - handling events optimized

## Security

1. **Validation data** - data valid
2. **size limit** - data < 1MB
3. **Authorization** - check read permissions

## Next steps

1. Implement `MiniAppChart`
2. Implement `ChartRenderer`
3. Implement `ChartDataProvider`
4. Implement `ChartInteractionManager`
5. Implement `ChartThemeManager`
6. Tests unitarios
