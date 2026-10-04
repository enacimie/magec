# Diseño: MiniAppEvent

## Visión general

El MiniAppEvent es el componente que gestiona los eventos de las mini-apps. Permite que las mini-apps emitan y escuchen eventos, facilitando la comunicación entre mini-apps y con la app principal.

## Responsabilidades

1. **Emitir** eventos desde mini-apps
2. **Escuchar** eventos en mini-apps
3. **Gestionar** el bus de eventos
4. **Notificar** eventos a observadores

## Arquitectura

```
MiniAppEvent
├── EventBus (bus de eventos)
├── EventEmitter (emisor de eventos)
├── EventListener (escuchador de eventos)
└── EventHistory (historial de eventos)
```

## Flujo de eventos

```
1. MiniAppEvent.emit(event)
   └── EventBus.emit(event)
       └── Notificar a todos los listeners
       └── Guardar en historial
   
2. MiniAppEvent.listen(eventType, listener)
   └── EventBus.listen(eventType, listener)
       └── Registrar listener
   
3. MiniAppEvent.unlisten(eventType, listener)
   └── EventBus.unlisten(eventType, listener)
       └── Desregistrar listener
```

## Componentes

### MiniAppEvent

```kotlin
class MiniAppEvent(
    private val bus: EventBus,
    private val history: EventHistory
) {
    /**
     * Emite un evento.
     */
    fun emit(event: MiniAppEventData) {
        bus.emit(event)
        history.add(event)
    }
    
    /**
     * Escucha eventos de un tipo.
     */
    fun listen(eventType: String, listener: (MiniAppEventData) -> Unit) {
        bus.listen(eventType, listener)
    }
    
    /**
     * Deja de escuchar eventos de un tipo.
     */
    fun unlisten(eventType: String, listener: (MiniAppEventData) -> Unit) {
        bus.unlisten(eventType, listener)
    }
    
    /**
     * Obtiene el historial de eventos.
     */
    fun getHistory(eventType: String? = null): List<MiniAppEventData> {
        return if (eventType != null) {
            history.getByType(eventType)
        } else {
            history.getAll()
        }
    }
    
    /**
     * Limpia el historial de eventos.
     */
    fun clearHistory() {
        history.clear()
    }
}
```

### EventBus

```kotlin
class EventBus {
    private val listeners = mutableMapOf<String, MutableList<(MiniAppEventData) -> Unit>>()
    
    fun emit(event: MiniAppEventData) {
        listeners[event.type]?.forEach { listener ->
            try {
                listener(event)
            } catch (e: Exception) {
                // Manejar error en listener
            }
        }
    }
    
    fun listen(eventType: String, listener: (MiniAppEventData) -> Unit) {
        val list = listeners.getOrPut(eventType) { mutableListOf() }
        list.add(listener)
    }
    
    fun unlisten(eventType: String, listener: (MiniAppEventData) -> Unit) {
        listeners[eventType]?.remove(listener)
    }
    
    fun clear() {
        listeners.clear()
    }
}
```

### EventHistory

```kotlin
class EventHistory(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_events", Context.MODE_PRIVATE)
    private val maxSize = 1000
    
    fun add(event: MiniAppEventData) {
        val events = getAll().toMutableList()
        events.add(0, event)
        
        // Limitar tamaño
        while (events.size > maxSize) {
            events.removeAt(events.size - 1)
        }
        
        save(events)
    }
    
    fun getAll(): List<MiniAppEventData> {
        val json = prefs.getString("events", "[]") ?: "[]"
        return gson.fromJson(json, Array<MiniAppEventData>::class.java).toList()
    }
    
    fun getByType(eventType: String): List<MiniAppEventData> {
        return getAll().filter { it.type == eventType }
    }
    
    fun clear() {
        prefs.edit().remove("events").apply()
    }
    
    private fun save(events: List<MiniAppEventData>) {
        val json = gson.toJson(events)
        prefs.edit().putString("events", json).apply()
    }
}
```

### Modelos de datos

```kotlin
data class MiniAppEventData(
    val id: String,
    val type: String,
    val miniAppId: String,
    val data: Map<String, Any>,
    val timestamp: Long = System.currentTimeMillis()
)
```

## Integración con UI

```kotlin
@Composable
fun EventScreen(
    viewModel: EventViewModel = koinViewModel()
) {
    val events by viewModel.events.collectAsState()
    
    LazyColumn {
        items(events, key = { it.id }) { event ->
            EventCard(event = event)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class EventException(message: String) : Exception(message) {
    class EmitFailed(message: String) : EventException(message)
    class ListenFailed(message: String) : EventException(message)
    class InvalidEvent(message: String) : EventException(message)
}
```

## Rendimiento

### Objetivos

- **Emisión:** < 5ms
- **Escucha:** < 1ms
- **Historial:** < 10ms

### Optimizaciones

1. **Caché de eventos** — eventos recientes en memoria
2. **Límite de historial** — máximo 1000 eventos
3. **Limpieza automática** — eliminar eventos antiguos

## Seguridad

1. **Validación de eventos** — eventos válidos
2. **Límite de tamaño** — eventos < 1KB
3. **Permisos** — solo mini-apps activas pueden emitir eventos

## Próximos pasos

1. Implementar `MiniAppEvent`
2. Implementar `EventBus`
3. Implementar `EventHistory`
4. Tests unitarios
