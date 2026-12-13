# Design: MiniAppEvent

## Overview

The MiniAppEvent component manages mini-app events. It lets mini-apps emit and listen to events, easing communication between mini-apps and with the host app.

## Responsibilities

1. **Emit** events from mini-apps
2. **Listen** to events in mini-apps
3. **Manage** the bus events
4. **Notify** events to observadores

## Architecture

```
MiniAppEvent
├── EventBus (bus events)
├── EventEmitter (emisor events)
├── EventListener (escuchador events)
└── EventHistory (history events)
```

## Flow events

```
1. MiniAppEvent.emit(event)
   └── EventBus.emit(event)
       └── Notify to all the listeners
       └── Save in history
   
2. MiniAppEvent.listen(eventType, listener)
   └── EventBus.listen(eventType, listener)
       └── Record listener
   
3. MiniAppEvent.unlisten(eventType, listener)
   └── EventBus.unlisten(eventType, listener)
       └── Unregister listener
```

## Components

### MiniAppEvent

```kotlin
class MiniAppEvent(
    private val bus: EventBus,
    private val history: EventHistory
) {
    /**
     * Emits an event.
     */
    fun emit(event: MiniAppEventData) {
        bus.emit(event)
        history.add(event)
    }
    
    /**
     * Escucha a type events.
     */
    fun listen(eventType: String, listener: (MiniAppEventData) -> Unit) {
        bus.listen(eventType, listener)
    }
    
    /**
     * listen Deja a type events.
     */
    fun unlisten(eventType: String, listener: (MiniAppEventData) -> Unit) {
        bus.unlisten(eventType, listener)
    }
    
    /**
     * Returns the history events.
     */
    fun getHistory(eventType: String? = null): List<MiniAppEventData> {
        return if (eventType != null) {
            history.getByType(eventType)
        } else {
            history.getAll()
        }
    }
    
    /**
     * Clears the history events.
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
                // Handle error in listener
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
        
        // Limitar size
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

### Modelos data

```kotlin
data class MiniAppEventData(
    val id: String,
    val type: String,
    val miniAppId: String,
    val data: Map<String, Any>,
    val timestamp: Long = System.currentTimeMillis()
)
```

## UI integration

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

## Error handling

```kotlin
sealed class EventException(message: String) : Exception(message) {
    class EmitFailed(message: String) : EventException(message)
    class ListenFailed(message: String) : EventException(message)
    class InvalidEvent(message: String) : EventException(message)
}
```

## Performance

### Objetivos

- **Emission:** < 5ms
- **Escucha:** < 1ms
- **Historial:** < 10ms

### Optimizations

1. **Cache events** - events recientes in memory
2. **history limit** - maximum 1000 events
3. **automatic cleanup** - delete old events

## Security

1. **Validation events** - events valid
2. **size limit** - events < 1KB
3. **Permissions** - only active mini-apps can emit events

## Next steps

1. Implement `MiniAppEvent`
2. Implement `EventBus`
3. Implement `EventHistory`
4. Tests unitarios
