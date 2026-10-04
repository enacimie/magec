# Diseño: MiniAppNotification

## Visión general

El MiniAppNotification es el componente que gestiona las notificaciones de las mini-apps. Permite que las mini-apps envíen notificaciones al usuario y gestiona su visualización.

## Responsabilidades

1. **Enviar** notificaciones desde mini-apps
2. **Mostrar** notificaciones al usuario
3. **Gestionar** el historial de notificaciones
4. **Configurar** preferencias de notificación

## Arquitectura

```
MiniAppNotification
├── NotificationSender (enviador de notificaciones)
├── NotificationDisplay (visualizador de notificaciones)
├── NotificationHistory (historial de notificaciones)
└── NotificationSettings (configuración de notificaciones)
```

## Flujo de notificación

```
1. MiniAppNotification.send(notification)
   └── NotificationSender.send(notification)
       └── Guardar en historial
       └── Mostrar al usuario
       └── Notificar a observadores
   
2. MiniAppNotification.display(notification)
   └── NotificationDisplay.display(notification)
       └── Mostrar en UI
       └── Manejar interacción
   
3. MiniAppNotification.clear(miniAppId)
   └── Eliminar notificaciones de una mini-app
   └── Actualizar historial
```

## Componentes

### MiniAppNotification

```kotlin
class MiniAppNotification(
    private val context: Context,
    private val sender: NotificationSender,
    private val display: NotificationDisplay,
    private val history: NotificationHistory,
    private val settings: NotificationSettings
) {
    private val _notifications = MutableStateFlow<List<MiniAppNotificationData>>(emptyList())
    val notifications: StateFlow<List<MiniAppNotificationData>> = _notifications.asStateFlow()
    
    /**
     * Envía una notificación.
     */
    fun send(notification: MiniAppNotificationData) {
        // Guardar en historial
        history.add(notification)
        
        // Actualizar estado
        _notifications.value = history.getAll()
        
        // Mostrar al usuario
        display.show(notification)
        
        // Notificar a observadores
        sender.send(notification)
    }
    
    /**
     * Obtiene las notificaciones de una mini-app.
     */
    fun getNotifications(miniAppId: String): List<MiniAppNotificationData> {
        return history.getByMiniApp(miniAppId)
    }
    
    /**
     * Limpia las notificaciones de una mini-app.
     */
    fun clear(miniAppId: String) {
        history.clear(miniAppId)
        _notifications.value = history.getAll()
    }
    
    /**
     * Obtiene todas las notificaciones.
     */
    fun getAll(): List<MiniAppNotificationData> {
        return history.getAll()
    }
    
    /**
     * Marca una notificación como leída.
     */
    fun markAsRead(notificationId: String) {
        history.markAsRead(notificationId)
        _notifications.value = history.getAll()
    }
    
    /**
     * Elimina una notificación.
     */
    fun delete(notificationId: String) {
        history.delete(notificationId)
        _notifications.value = history.getAll()
    }
}
```

### NotificationSender

```kotlin
class NotificationSender(
    private val context: Context
) {
    fun send(notification: MiniAppNotificationData) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val builder = NotificationCompat.Builder(context, notification.channelId)
            .setSmallIcon(notification.iconRes)
            .setContentTitle(notification.title)
            .setContentText(notification.message)
            .setPriority(notification.priority)
            .setAutoCancel(true)
        
        notificationManager.notify(notification.id.hashCode(), builder.build())
    }
}
```

### NotificationDisplay

```kotlin
class NotificationDisplay {
    fun show(notification: MiniAppNotificationData) {
        // Mostrar notificación en UI
        // (snackbar, banner, etc.)
    }
}
```

### NotificationHistory

```kotlin
class NotificationHistory(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_notifications", Context.MODE_PRIVATE)
    
    fun add(notification: MiniAppNotificationData) {
        val notifications = getAll().toMutableList()
        notifications.add(0, notification)
        save(notifications)
    }
    
    fun getAll(): List<MiniAppNotificationData> {
        val json = prefs.getString("notifications", "[]") ?: "[]"
        return gson.fromJson(json, Array<MiniAppNotificationData>::class.java).toList()
    }
    
    fun getByMiniApp(miniAppId: String): List<MiniAppNotificationData> {
        return getAll().filter { it.miniAppId == miniAppId }
    }
    
    fun markAsRead(notificationId: String) {
        val notifications = getAll().map { notification ->
            if (notification.id == notificationId) {
                notification.copy(isRead = true)
            } else {
                notification
            }
        }
        save(notifications)
    }
    
    fun delete(notificationId: String) {
        val notifications = getAll().filter { it.id != notificationId }
        save(notifications)
    }
    
    fun clear(miniAppId: String) {
        val notifications = getAll().filter { it.miniAppId != miniAppId }
        save(notifications)
    }
    
    private fun save(notifications: List<MiniAppNotificationData>) {
        val json = gson.toJson(notifications)
        prefs.edit().putString("notifications", json).apply()
    }
}
```

### NotificationSettings

```kotlin
class NotificationSettings(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_notification_settings", Context.MODE_PRIVATE)
    
    fun isEnabled(miniAppId: String): Boolean {
        return prefs.getBoolean("enabled_$miniAppId", true)
    }
    
    fun setEnabled(miniAppId: String, enabled: Boolean) {
        prefs.edit().putBoolean("enabled_$miniAppId", enabled).apply()
    }
    
    fun getChannelId(miniAppId: String): String {
        return prefs.getString("channel_$miniAppId", "default") ?: "default"
    }
    
    fun setChannelId(miniAppId: String, channelId: String) {
        prefs.edit().putString("channel_$miniAppId", channelId).apply()
    }
}
```

### MiniAppNotificationData

```kotlin
data class MiniAppNotificationData(
    val id: String,
    val miniAppId: String,
    val title: String,
    val message: String,
    val iconRes: Int,
    val channelId: String = "default",
    val priority: Int = NotificationCompat.PRIORITY_DEFAULT,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
```

## Integración con UI

```kotlin
@Composable
fun NotificationScreen(
    viewModel: NotificationViewModel = koinViewModel()
) {
    val notifications by viewModel.notifications.collectAsState()
    
    LazyColumn {
        items(notifications, key = { it.id }) { notification ->
            NotificationCard(
                notification = notification,
                onClick = { viewModel.markAsRead(notification.id) },
                onDelete = { viewModel.delete(notification.id) }
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class NotificationException(message: String) : Exception(message) {
    class SendFailed(message: String) : NotificationException(message)
    class DisplayFailed(message: String) : NotificationException(message)
    class StorageFailed(message: String) : NotificationException(message)
}
```

## Rendimiento

### Objetivos

- **Envío:** < 50ms
- **Visualización:** < 10ms
- **Persistencia:** < 20ms

### Optimizaciones

1. **Caché en memoria** — notificaciones recientes
2. **Persistencia asíncrona** — no bloquear UI
3. **Límite de historial** — máximo 100 notificaciones

## Seguridad

1. **Validación de datos** — notificaciones válidas
2. **Límite de tamaño** — mensajes < 1KB
3. **Permisos** — solo mini-apps activas pueden enviar

## Próximos pasos

1. Implementar `MiniAppNotification`
2. Implementar `NotificationSender`
3. Implementar `NotificationDisplay`
4. Implementar `NotificationHistory`
5. Implementar `NotificationSettings`
6. Tests unitarios
