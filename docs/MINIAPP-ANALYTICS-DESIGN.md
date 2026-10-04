# Diseño: MiniAppAnalytics

## Visión general

El MiniAppAnalytics es el componente que gestiona la analítica de las mini-apps. Permite rastrear eventos, vistas de pantalla y métricas de uso para cada mini-app.

## Responsabilidades

1. **Rastrear** eventos de mini-apps
2. **Medir** vistas de pantalla
3. **Calcular** métricas de uso
4. **Reportar** datos de analítica

## Arquitectura

```
MiniAppAnalytics
├── EventTracker (rastreador de eventos)
├── ScreenTracker (rastreador de vistas)
├── MetricsCalculator (calculador de métricas)
└── AnalyticsReporter (reportador de analítica)
```

## Flujo de analítica

```
1. MiniAppAnalytics.trackEvent(event)
   └── EventTracker.track(event)
       └── Guardar en almacenamiento local
       └── Enviar al servidor
   
2. MiniAppAnalytics.trackScreenView(screen)
   └── ScreenTracker.track(screen)
       └── Guardar en almacenamiento local
       └── Enviar al servidor
   
3. MiniAppAnalytics.getMetrics(miniAppId)
   └── MetricsCalculator.calculate(miniAppId)
       └── Retornar métricas
```

## Componentes

### MiniAppAnalytics

```kotlin
class MiniAppAnalytics(
    private val eventTracker: EventTracker,
    private val screenTracker: ScreenTracker,
    private val metricsCalculator: MetricsCalculator,
    private val reporter: AnalyticsReporter
) {
    /**
     * Rastrea un evento.
     */
    fun trackEvent(event: MiniAppEvent) {
        eventTracker.track(event)
        reporter.report(event)
    }
    
    /**
     * Rastrea una vista de pantalla.
     */
    fun trackScreenView(screen: MiniAppScreenView) {
        screenTracker.track(screen)
        reporter.report(screen)
    }
    
    /**
     * Obtiene las métricas de una mini-app.
     */
    fun getMetrics(miniAppId: String): MiniAppMetrics {
        return metricsCalculator.calculate(miniAppId)
    }
    
    /**
     * Obtiene todas las métricas.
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
        // Enviar evento al servidor
    }
    
    fun report(screen: MiniAppScreenView) {
        // Enviar vista de pantalla al servidor
    }
}
```

### Modelos de datos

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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class AnalyticsException(message: String) : Exception(message) {
    class TrackingFailed(message: String) : AnalyticsException(message)
    class CalculationFailed(message: String) : AnalyticsException(message)
    class ReportFailed(message: String) : AnalyticsException(message)
}
```

## Rendimiento

### Objetivos

- **Rastreo de eventos:** < 5ms
- **Rastreo de vistas:** < 5ms
- **Cálculo de métricas:** < 10ms
- **Reporte:** < 50ms

### Optimizaciones

1. **Caché en memoria** — métricas recientes
2. **Cálculo incremental** — solo calcular cambios
3. **Reporte asíncrono** — no bloquear UI

## Seguridad

1. **Validación de datos** — eventos válidos
2. **Límite de tamaño** — eventos < 1KB
3. **Permisos** — solo mini-apps activas pueden rastrear

## Próximos pasos

1. Implementar `MiniAppAnalytics`
2. Implementar `EventTracker`
3. Implementar `ScreenTracker`
4. Implementar `MetricsCalculator`
5. Implementar `AnalyticsReporter`
6. Tests unitarios
