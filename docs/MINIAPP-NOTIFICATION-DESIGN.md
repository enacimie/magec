# Design: MiniAppNotification

## Overview

The MiniAppNotification manages the notifications for mini-apps. It provides notifications push with actions and deep links.

## Responsibilities

1. **Show** notifications defined in YAML
2. **Manage** notification actions
3. **Handle** deep links
4. **Notify** notification changes

## Architecture

```
MiniAppNotification
├── NotificationRenderer (notification renderer)
├── NotificationActionManager (manager actions)
├── DeepLinkManager (deep manager links)
└── NotificationErrorHandler (error handler)
```

## notification Flow

```
1. MiniAppNotification.show(notification)
   └── NotificationRenderer.show(notification)
       └── Show notification
       └── Configure actions
       └── Return NotificationView
   
2. MiniAppNotification.executeAction(action)
   └── NotificationActionManager.execute(action)
       └── Navigate
       └── Open URL
       └── Custom
   
3. MiniAppNotification.handleDeepLink(url)
   └── DeepLinkManager.handle(url)
       └── Parse URL
       └── Navigate to destino
```

## Components

### MiniAppNotification

```kotlin
class MiniAppNotification(
    private val renderer: NotificationRenderer,
    private val actionManager: NotificationActionManager,
    private val deepLinkManager: DeepLinkManager,
    private val errorHandler: NotificationErrorHandler
) {
    /**
     * Reveals a notification.
     */
    @Composable
    fun Show(notification: MiniAppNotificationData) {
        renderer.Show(notification)
    }
    
    /**
     * Runs a notification action.
     */
    fun executeAction(action: NotificationAction) {
        actionManager.execute(action)
    }
    
    /**
     * Handles a deep link.
     */
    fun handleDeepLink(url: String) {
        deepLinkManager.handle(url)
    }
    
    /**
     * Checks if there is a notification visible.
     */
    fun isVisible(): Boolean {
        return renderer.isVisible()
    }
    
    /**
     * Handles a notification error.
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
                // Title
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleMedium
                )
                
                // Message
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                // Actions
                if (notification.actions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row {
                        notification.actions.forEach { action ->
                            TextButton(
                                onClick = { /* Run action */ }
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
            NotificationActionType.OPEN_URL -> { /* Open URL */ }
            NotificationActionType.DISMISS -> { /* Discard */ }
            NotificationActionType.CUSTOM -> { /* Action custom */ }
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

## UI integration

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

## Error handling

```kotlin
sealed class NotificationException(message: String) : Exception(message) {
    class InvalidNotification(message: String) : NotificationException(message)
    class ActionFailed(message: String) : NotificationException(message)
    class DeepLinkFailed(message: String) : NotificationException(message)
}
```

## Performance

### Objetivos

- **Shown:** < 16ms
- **Action:** < 10ms
- **Deep link:** < 100ms

### Optimizations

1. **notification cache** - notification in memory
2. **conditional rendering** - only render if is visible
3. **Deep link efficient** - deep link optimized

## Security

1. **notification validation** - notification valid
2. **deep validation link** - deep link valid
3. **HTML escape** - avoid XSS in messages

## Next steps

1. Implement `MiniAppNotification`
2. Implement `NotificationRenderer`
3. Implement `NotificationActionManager`
4. Implement `DeepLinkManager`
5. Implement `NotificationErrorHandler`
6. Tests unitarios
