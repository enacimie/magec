# Diseño: MiniAppNotification

## Visión general

El MiniAppNotification es el componente que gestiona las notificaciones de las mini-apps. Proporciona notificaciones push con acciones y deep links.

## Responsabilidades

1. **Mostrar** notificaciones definidas en YAML
2. **Gestionar** acciones de notificación
3. **Manejar** deep links
4. **Notificar** cambios de notificación

## Arquitectura

```
MiniAppNotification
├── NotificationRenderer (renderizador de notificaciones)
├── NotificationActionManager (gestor de acciones)
├── DeepLinkManager (gestor de deep links)
└── NotificationErrorHandler (manejador de errores)
```

## Flujo de notificación

```
1. MiniAppNotification.show(notification)
   └── NotificationRenderer.show(notification)
       └── Mostrar notificación
       └── Configurar acciones
       └── Retornar NotificationView
   
2. MiniAppNotification.executeAction(action)
   └── NotificationActionManager.execute(action)
       └── Navegar
       └── Abrir URL
       └── Personalizado
   
3. MiniAppNotification.handleDeepLink(url)
   └── DeepLinkManager.handle(url)
       └── Parsear URL
       └── Navegar a destino
```

## Componentes

### MiniAppNotification

```kotlin
class MiniAppNotification(
    private val renderer: NotificationRenderer,
    private val actionManager: NotificationActionManager,
    private val deepLinkManager: DeepLinkManager,
    private val errorHandler: NotificationErrorHandler
) {
    /**
     * Muestra una notificación.
     */
    @Composable
    fun Show(notification: MiniAppNotificationData) {
        renderer.Show(notification)
    }
    
    /**
     * Ejecuta una acción de notificación.
     */
    fun executeAction(action: NotificationAction) {
        actionManager.execute(action)
    }
    
    /**
     * Maneja un deep link.
     */
    fun handleDeepLink(url: String) {
        deepLinkManager.handle(url)
    }
    
    /**
     * Verifica si hay una notificación visible.
     */
    fun isVisible(): Boolean {
        return renderer.isVisible()
    }
    
    /**
     * Maneja un error de notificación.
     */
    fun handleError(error: String): String {
        return errorHandler.handle(error)
    }
}

data class MiniAppNotificationData(
    val title: String,
    val message: String,
    val icon: String? = null,
    val actions: List<NotificationAction> = emptyList(),
    val deepLink: String? = null
)

data class NotificationAction(
    val label: String,
    val type: NotificationActionType,
    val value: String? = null
)

enum class NotificationActionType {
    NAVIGATE,
    OPEN_URL,
    DISMISS,
    CUSTOM
}
```

### NotificationRenderer

```kotlin
class NotificationRenderer {
    private var isVisible = false
    
    @Composable
    fun Show(notification: MiniAppNotificationData) {
        isVisible = true
        
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                // Título
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleMedium
                )
                
                // Mensaje
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                // Acciones
                if (notification.actions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row {
                        notification.actions.forEach { action ->
                            TextButton(
                                onClick = { /* Ejecutar acción */ }
                            ) {
                                Text(action.label)
                            }
                        }
                    }
                }
            }
        }
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
}
```

### NotificationActionManager

```kotlin
class NotificationActionManager(
    private val navController: NavController
) {
    fun execute(action: NotificationAction) {
        when (action.type) {
            NotificationActionType.NAVIGATE -> navController.navigate(action.value ?: "")
            NotificationActionType.OPEN_URL -> { /* Abrir URL */ }
            NotificationActionType.DISMISS -> { /* Descartar */ }
            NotificationActionType.CUSTOM -> { /* Acción personalizada */ }
        }
    }
}
```

### DeepLinkManager

```kotlin
class DeepLinkManager(
    private val navController: NavController
) {
    fun handle(url: String) {
        val uri = Uri.parse(url)
        val path = uri.path ?: return
        
        when {
            path.startsWith("/product/") -> {
                val productId = path.substringAfter("/product/")
                navController.navigate("product/$productId")
            }
            path.startsWith("/category/") -> {
                val categoryId = path.substringAfter("/category/")
                navController.navigate("category/$categoryId")
            }
            else -> {
                navController.navigate(path)
            }
        }
    }
}
```

### NotificationErrorHandler

```kotlin
class NotificationErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("network") -> "Network error. Please check your connection."
            error.contains("invalid") -> "Invalid notification."
            error.contains("expired") -> "Notification expired."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun NotificationScreen(
    viewModel: NotificationViewModel = koinViewModel()
) {
    val notification by viewModel.notification.collectAsState()
    
    notification?.let {
        MiniAppNotification.Show(it)
    }
}
```

## Manejo de errores

```kotlin
sealed class NotificationException(message: String) : Exception(message) {
    class InvalidNotification(message: String) : NotificationException(message)
    class ActionFailed(message: String) : NotificationException(message)
    class DeepLinkFailed(message: String) : NotificationException(message)
}
```

## Rendimiento

### Objetivos

- **Mostrado:** < 16ms
- **Acción:** < 10ms
- **Deep link:** < 100ms

### Optimizaciones

1. **Caché de notificación** — notificación en memoria
2. **Renderizado condicional** — solo renderizar si está visible
3. **Deep link eficiente** — deep link optimizado

## Seguridad

1. **Validación de notificación** — notificación válida
2. **Validación de deep link** — deep link válido
3. **Escape de HTML** — evitar XSS en mensajes

## Próximos pasos

1. Implementar `MiniAppNotification`
2. Implementar `NotificationRenderer`
3. Implementar `NotificationActionManager`
4. Implementar `DeepLinkManager`
5. Implementar `NotificationErrorHandler`
6. Tests unitarios
