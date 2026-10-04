# Diseño: MiniAppStat

## Visión general

El MiniAppStat es el componente que gestiona las estadísticas de las mini-apps. Proporciona renderizado de widgets de estadísticas con datos en tiempo real.

## Responsabilidades

1. **Renderizar** estadísticas definidas en YAML
2. **Calcular** valores estadísticos
3. **Formatear** valores para mostrar
4. **Actualizar** datos en tiempo real

## Arquitectura

```
MiniAppStat
├── StatRenderer (renderizador de estadísticas)
├── StatCalculator (calculador de estadísticas)
├── StatFormatter (formateador de estadísticas)
└── StatDataProvider (proveedor de datos)
```

## Flujo de estadística

```
1. MiniAppStat.render(widget)
   └── StatRenderer.render(widget)
       └── Obtener datos
       └── Calcular valor
       └── Formatear valor
       └── Retornar StatView
   
2. MiniAppStat.refresh()
   └── StatDataProvider.refresh()
       └── Actualizar datos
       └── Re-renderizar estadística
```

## Componentes

### MiniAppStat

```kotlin
class MiniAppStat(
    private val renderer: StatRenderer,
    private val calculator: StatCalculator,
    private val formatter: StatFormatter,
    private val dataProvider: StatDataProvider
) {
    /**
     * Renderiza una estadística.
     */
    @Composable
    fun Render(widget: Widget) {
        renderer.Render(widget)
    }
    
    /**
     * Actualiza la estadística.
     */
    fun refresh() {
        dataProvider.refresh()
    }
    
    /**
     * Calcula el valor de una estadística.
     */
    fun calculate(widget: Widget): Any? {
        return calculator.calculate(widget)
    }
    
    /**
     * Formatea el valor de una estadística.
     */
    fun format(value: Any?): String {
        return formatter.format(value)
    }
}
```

### StatRenderer

```kotlin
class StatRenderer {
    
    @Composable
    fun Render(widget: Widget) {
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
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = formatValue(widget),
                    style = MaterialTheme.typography.headlineLarge
                )
            }
        }
    }
    
    private fun formatValue(widget: Widget): String {
        return when (widget.expression) {
            null -> "0"
            else -> {
                // Calcular y formatear valor
                "0"
            }
        }
    }
}
```

### StatCalculator

```kotlin
class StatCalculator {
    
    fun calculate(widget: Widget): Any? {
        return when {
            widget.expression?.startsWith("count(") == true -> calculateCount(widget)
            widget.expression?.startsWith("sum(") == true -> calculateSum(widget)
            widget.expression?.startsWith("avg(") == true -> calculateAvg(widget)
            else -> null
        }
    }
    
    private fun calculateCount(widget: Widget): Int {
        // Calcular count
        return 0
    }
    
    private fun calculateSum(widget: Widget): Double {
        // Calcular sum
        return 0.0
    }
    
    private fun calculateAvg(widget: Widget): Double {
        // Calcular avg
        return 0.0
    }
}
```

### StatFormatter

```kotlin
class StatFormatter {
    
    fun format(value: Any?): String {
        return when (value) {
            null -> "0"
            is Int -> formatInt(value)
            is Long -> formatLong(value)
            is Double -> formatDouble(value)
            is Float -> formatFloat(value)
            is String -> value
            else -> value.toString()
        }
    }
    
    private fun formatInt(value: Int): String {
        return NumberFormat.getNumberInstance().format(value)
    }
    
    private fun formatLong(value: Long): String {
        return NumberFormat.getNumberInstance().format(value)
    }
    
    private fun formatDouble(value: Double): String {
        return NumberFormat.getNumberInstance().format(value)
    }
    
    private fun formatFloat(value: Float): String {
        return NumberFormat.getNumberInstance().format(value)
    }
}
```

### StatDataProvider

```kotlin
class StatDataProvider(
    private val httpClient: HttpClient
) {
    fun getData(widget: Widget): Any? {
        return when {
            widget.expression?.startsWith("count(") == true -> getCountData(widget)
            widget.expression?.startsWith("sum(") == true -> getSumData(widget)
            widget.expression?.startsWith("avg(") == true -> getAvgData(widget)
            else -> null
        }
    }
    
    fun refresh() {
        // Actualizar datos
    }
    
    private fun getCountData(widget: Widget): Any? {
        // Obtener datos de count
        return null
    }
    
    private fun getSumData(widget: Widget): Any? {
        // Obtener datos de sum
        return null
    }
    
    private fun getAvgData(widget: Widget): Any? {
        // Obtener datos de avg
        return null
    }
}
```

## Integración con UI

```kotlin
@Composable
fun StatScreen(
    viewModel: StatViewModel = koinViewModel()
) {
    val stats by viewModel.stats.collectAsState()
    
    LazyColumn {
        items(stats, key = { it.label }) { stat ->
            StatCard(stat = stat)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class StatException(message: String) : Exception(message) {
    class CalculationFailed(message: String) : StatException(message)
    class FormatFailed(message: String) : StatException(message)
    class DataLoadFailed(message: String) : StatException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Cálculo:** < 10ms
- **Formateo:** < 5ms

### Optimizaciones

1. **Caché de valores** — valores en memoria
2. **Cálculo incremental** — calcular solo cambios
3. **Formateo eficiente** — formateo precalculado

## Seguridad

1. **Validación de datos** — datos válidos
2. **Límite de tamaño** — datos < 1MB
3. **Autorización** — verificar permisos de lectura

## Próximos pasos

1. Implementar `MiniAppStat`
2. Implementar `StatRenderer`
3. Implementar `StatCalculator`
4. Implementar `StatFormatter`
5. Implementar `StatDataProvider`
6. Tests unitarios
