# Design: MiniAppStat

## Overview

The MiniAppStat manages the stats for mini-apps. It provides widgets stats rendered with data in real time.

## Responsibilities

1. **Render** stats defined in YAML
2. **Compute** values statistical
3. **Format** values for show
4. **Update** data in real time

## Architecture

```
MiniAppStat
├── StatRenderer (stat renderer)
├── StatCalculator (stats calculador)
├── StatFormatter (stats formateador)
└── StatDataProvider (proveedor data)
```

## stat Flow

```
1. MiniAppStat.render(widget)
   └── StatRenderer.render(widget)
       └── Get data
       └── Compute value
       └── Format value
       └── Return StatView
   
2. MiniAppStat.refresh()
   └── StatDataProvider.refresh()
       └── Update data
       └── Re-renderizar stat
```

## Components

### MiniAppStat

```kotlin
class MiniAppStat(
    private val renderer: StatRenderer,
    private val calculator: StatCalculator,
    private val formatter: StatFormatter,
    private val dataProvider: StatDataProvider
) {
    /**
     * Renders a stat.
     */
    @Composable
    fun Render(widget: Widget) {
        renderer.Render(widget)
    }
    
    /**
     * Updates the stat.
     */
    fun refresh() {
        dataProvider.refresh()
    }
    
    /**
     * Computes a stat value.
     */
    fun calculate(widget: Widget): Any? {
        return calculator.calculate(widget)
    }
    
    /**
     * Formatea a stat value.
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
                // Compute and format value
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
        // Compute count
        return 0
    }
    
    private fun calculateSum(widget: Widget): Double {
        // Compute sum
        return 0.0
    }
    
    private fun calculateAvg(widget: Widget): Double {
        // Compute avg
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
        // Update data
    }
    
    private fun getCountData(widget: Widget): Any? {
        // Get count data
        return null
    }
    
    private fun getSumData(widget: Widget): Any? {
        // Get sum data
        return null
    }
    
    private fun getAvgData(widget: Widget): Any? {
        // Get avg data
        return null
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class StatException(message: String) : Exception(message) {
    class CalculationFailed(message: String) : StatException(message)
    class FormatFailed(message: String) : StatException(message)
    class DataLoadFailed(message: String) : StatException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Computation:** < 10ms
- **Formateo:** < 5ms

### Optimizations

1. **values cache** - values in memory
2. **incremental computation** - compute only changes
3. **efficient formateo** - formateo precalculado

## Security

1. **Validation data** - data valid
2. **size limit** - data < 1MB
3. **Authorization** - check read permissions

## Next steps

1. Implement `MiniAppStat`
2. Implement `StatRenderer`
3. Implement `StatCalculator`
4. Implement `StatFormatter`
5. Implement `StatDataProvider`
6. Tests unitarios
