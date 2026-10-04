# Diseño: MiniAppChart

## Visión general

El MiniAppChart es el componente que gestiona los gráficos de las mini-apps. Proporciona renderizado de gráficos de barras, líneas, pastel y área.

## Responsabilidades

1. **Renderizar** gráficos definidos en YAML
2. **Cargar** datos de gráficos
3. **Gestionar** interacción con gráficos
4. **Actualizar** datos en tiempo real

## Arquitectura

```
MiniAppChart
├── ChartRenderer (renderizador de gráficos)
├── ChartDataProvider (proveedor de datos)
├── ChartInteractionManager (gestor de interacción)
└── ChartThemeManager (gestor de tema)
```

## Flujo de gráfico

```
1. MiniAppChart.render(widget)
   └── ChartRenderer.render(widget)
       └── Obtener datos
       └── Renderizar gráfico
       └── Retornar ChartView
   
2. MiniAppChart.refresh()
   └── ChartDataProvider.refresh()
       └── Actualizar datos
       └── Re-renderizar gráfico
```

## Componentes

### MiniAppChart

```kotlin
class MiniAppChart(
    private val renderer: ChartRenderer,
    private val dataProvider: ChartDataProvider,
    private val interactionManager: ChartInteractionManager,
    private val themeManager: ChartThemeManager
) {
    /**
     * Renderiza un gráfico.
     */
    @Composable
    fun Render(widget: Widget) {
        renderer.Render(widget)
    }
    
    /**
     * Actualiza el gráfico.
     */
    fun refresh() {
        dataProvider.refresh()
    }
    
    /**
     * Obtiene los datos del gráfico.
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
            
            // Renderizar gráfico de barras
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Implementación de gráfico de barras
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
            
            // Renderizar gráfico de líneas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Implementación de gráfico de líneas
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
            
            // Renderizar gráfico de pastel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Implementación de gráfico de pastel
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
            
            // Renderizar gráfico de área
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                // Implementación de gráfico de área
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
        // Actualizar datos
    }
    
    private fun getStatData(widget: Widget): ChartData? {
        // Obtener datos de estadística
        return null
    }
    
    private fun getChartData(widget: Widget): ChartData? {
        // Obtener datos de gráfico
        return null
    }
    
    private fun getListData(widget: Widget): ChartData? {
        // Obtener datos de lista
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
        // Manejar clic en gráfico
    }
    
    fun onChartLongPress(dataPoint: ChartDataPoint) {
        // Manejar pulsación larga en gráfico
    }
    
    fun onChartSwipe(direction: SwipeDirection) {
        // Manejar deslizamiento en gráfico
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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class ChartException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ChartException(message)
    class DataLoadFailed(message: String) : ChartException(message)
    class InvalidChartType(message: String) : ChartException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Carga de datos:** < 200ms
- **Interacción:** < 16ms

### Optimizaciones

1. **Caché de datos** — datos en memoria
2. **Renderizado incremental** — renderizar solo cambios
3. **Interacción eficiente** — manejo de eventos optimizado

## Seguridad

1. **Validación de datos** — datos válidos
2. **Límite de tamaño** — datos < 1MB
3. **Autorización** — verificar permisos de lectura

## Próximos pasos

1. Implementar `MiniAppChart`
2. Implementar `ChartRenderer`
3. Implementar `ChartDataProvider`
4. Implementar `ChartInteractionManager`
5. Implementar `ChartThemeManager`
6. Tests unitarios
