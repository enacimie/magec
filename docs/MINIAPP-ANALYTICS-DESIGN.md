# Design: MiniAppAnalytics

## Overview

The MiniAppAnalytics component manages mini-app analytics. It lets you track events, screen views and usage metrics for each mini-app.

## Responsibilities

1. **Track** mini-app events
2. **Measure** screen views
3. **Compute** use metrics
4. **Report** analytics data

## Architecture

```
MiniAppAnalytics
├── EventTracker (rastreador events)
├── ScreenTracker (views rastreador)
├── MetricsCalculator (calculador metrics)
└── AnalyticsReporter (analytics reporter)
```

## analytics Flow

```
1. MiniAppAnalytics.trackEvent(event)
   └── EventTracker.track(event)
       └── Save in storage local
       └── Send on the server
   
2. MiniAppAnalytics.trackScreenView(screen)
   └── ScreenTracker.track(screen)
       └── Save in storage local
       └── Send on the server
   
3. MiniAppAnalytics.getMetrics(miniAppId)
   └── MetricsCalculator.calculate(miniAppId)
       └── Return metrics
```

## Components

### MiniAppAnalytics

```kotlin
class MiniAppAnalytics(
    private val eventTracker: EventTracker,
    private val screenTracker: ScreenTracker,
    private val metricsCalculator: MetricsCalculator,
    private val reporter: AnalyticsReporter
) {
    /**
     * Tracks an event.
     */
    fun trackEvent(event: MiniAppEvent) {
        eventTracker.track(event)
        reporter.report(event)
    }
    
    /**
     * Tracks to screen view.
     */
    fun trackScreenView(screen: MiniAppScreenView) {
        screenTracker.track(screen)
        reporter.report(screen)
    }
    
    /**
     * Returns the metrics of the mini-app.
     */
    fun getMetrics(miniAppId: String): MiniAppMetrics {
        return metricsCalculator.calculate(miniAppId)
    }
    
    /**
     * Returns all the metrics.
     */
    fun getAllMetrics(): Map<String, MiniAppMetrics> {
        return metricsCalculator.calculateAll()
    }
}
```

### EventTracker

```kotlin
class EventTracker(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_events", Context.MODE_PRIVATE)
    
    fun track(event: MiniAppEvent) {
        val events = getAll().toMutableList()
        events.add(0, event)
        save(events)
    }
    
    fun getAll(): List<MiniAppEvent> {
        val json = prefs.getString("events", "[]") ?: "[]"
        return gson.fromJson(json, Array<MiniAppEvent>::class.java).toList()
    }
    
    fun getByMiniApp(miniAppId: String): List<MiniAppEvent> {
        return getAll().filter { it.miniAppId == miniAppId }
    }
    
    fun clear(miniAppId: String) {
        val events = getAll().filter { it.miniAppId != miniAppId }
        save(events)
    }
    
    private fun save(events: List<MiniAppEvent>) {
        val json = gson.toJson(events)
        prefs.edit().putString("events", json).apply()
    }
}
```

### ScreenTracker

```kotlin
class ScreenTracker(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_screens", Context.MODE_PRIVATE)
    
    fun track(screen: MiniAppScreenView) {
        val screens = getAll().toMutableList()
        screens.add(0, screen)
        save(screens)
    }
    
    fun getAll(): List<MiniAppScreenView> {
        val json = prefs.getString("screens", "[]") ?: "[]"
        return gson.fromJson(json, Array<MiniAppScreenView>::class.java).toList()
    }
    
    fun getByMiniApp(miniAppId: String): List<MiniAppScreenView> {
        return getAll().filter { it.miniAppId == miniAppId }
    }
    
    fun clear(miniAppId: String) {
        val screens = getAll().filter { it.miniAppId != miniAppId }
        save(screens)
    }
    
    private fun save(screens: List<MiniAppScreenView>) {
        val json = gson.toJson(screens)
        prefs.edit().putString("screens", json).apply()
    }
}
```

### MetricsCalculator

```kotlin
class MetricsCalculator(
    private val eventTracker: EventTracker,
    private val screenTracker: ScreenTracker
) {
    fun calculate(miniAppId: String): MiniAppMetrics {
        val events = eventTracker.getByMiniApp(miniAppId)
        val screens = screenTracker.getByMiniApp(miniAppId)
        
        return MiniAppMetrics(
            miniAppId = miniAppId,
            totalEvents = events.size,
            totalScreenViews = screens.size,
            uniqueScreens = screens.map { it.screenId }.distinct().size,
            lastUsed = screens.maxOfOrNull { it.timestamp } ?: 0,
            averageSessionDuration = calculateAverageSessionDuration(screens)
        )
    }
    
    fun calculateAll(): Map<String, MiniAppMetrics> {
        val allEvents = eventTracker.getAll()
        val allScreens = screenTracker.getAll()
        
        val miniAppIds = (allEvents.map { it.miniAppId } + allScreens.map { it.miniAppId }).distinct()
        
        return miniAppIds.associateWith { calculate(it) }
    }
    
    private fun calculateAverageSessionDuration(screens: List<MiniAppScreenView>): Long {
        if (screens.isEmpty()) return 0
        
        val sorted = screens.sortedBy { it.timestamp }
        val durations = sorted.zipWithNext { a, b -> b.timestamp - a.timestamp }
        
        return if (durations.isNotEmpty()) durations.average().toLong() else 0
    }
}
```

### AnalyticsReporter

```kotlin
class AnalyticsReporter(
    private val httpClient: HttpClient
) {
    fun report(event: MiniAppEvent) {
        // Send event on the server
    }
    
    fun report(screen: MiniAppScreenView) {
        // Send screen view on the server
    }
}
```

### Modelos data

```kotlin
data class MiniAppEvent(
    val id: String,
    val miniAppId: String,
    val type: String,
    val data: Map<String, Any>,
    val timestamp: Long = System.currentTimeMillis()
)

data class MiniAppScreenView(
    val id: String,
    val miniAppId: String,
    val screenId: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class MiniAppMetrics(
    val miniAppId: String,
    val totalEvents: Int,
    val totalScreenViews: Int,
    val uniqueScreens: Int,
    val lastUsed: Long,
    val averageSessionDuration: Long
)
```

## UI integration

```kotlin
@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = koinViewModel()
) {
    val metrics by viewModel.metrics.collectAsState()
    
    LazyColumn {
        items(metrics.entries.toList(), key = { it.key }) { (miniAppId, metrics) ->
            MetricsCard(
                miniAppId = miniAppId,
                metrics = metrics
            )
        }
    }
}
```

## Error handling

```kotlin
sealed class AnalyticsException(message: String) : Exception(message) {
    class TrackingFailed(message: String) : AnalyticsException(message)
    class CalculationFailed(message: String) : AnalyticsException(message)
    class ReportFailed(message: String) : AnalyticsException(message)
}
```

## Performance

### Objetivos

- **Rastreo events:** < 5ms
- **views rastreo:** < 5ms
- **Metrics computation:** < 10ms
- **Reporte:** < 50ms

### Optimizations

1. **Cache in memory** - metrics recientes
2. **incremental computation** - only compute changes
3. **asynchronous reporte** - do not block the UI

## Security

1. **Validation data** - events valid
2. **size limit** - events < 1KB
3. **Permissions** - only active mini-apps can track

## Next steps

1. Implement `MiniAppAnalytics`
2. Implement `EventTracker`
3. Implement `ScreenTracker`
4. Implement `MetricsCalculator`
5. Implement `AnalyticsReporter`
6. Tests unitarios
