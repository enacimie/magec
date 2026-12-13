# Design: MiniAppPermissionState

## Overview

The MiniAppPermissionState manages the states permissions for mini-apps. It provides request permissions with explanations and actions.

## Responsibilities

1. **Render** states permissions defined in YAML
2. **Show** request permissions
3. **Manage** granting permissions
4. **Notify** changes permissions

## Architecture

```
MiniAppPermissionState
├── PermissionStateRenderer (state renderer)
├── PermissionState (state permissions)
├── PermissionRequester (solicitador permissions)
└── PermissionStateNotifier (state notifier)
```

## Flow state permissions

```
1. MiniAppPermissionState.render(permission, config)
   └── PermissionStateRenderer.render(permission, config)
       └── Show permission icon
       └── Show explanation
       └── Show solicitud action
       └── Return PermissionStateView
   
2. MiniAppPermissionState.request(permission)
   └── PermissionRequester.request(permission)
       └── Request permission
       └── Return PermissionResult
```

## Components

### MiniAppPermissionState

```kotlin
class MiniAppPermissionState(
    private val renderer: PermissionStateRenderer,
    private val state: PermissionState,
    private val requester: PermissionRequester,
    private val notifier: PermissionStateNotifier
) {
    /**
     * Renders a permission state.
     */
    @Composable
    fun Render(permission: String, config: PermissionStateConfig? = null) {
        renderer.Render(permission, config)
    }
    
    /**
     * Requests a permission.
     */
    suspend fun request(permission: String): PermissionResult {
        return requester.request(permission)
    }
    
    /**
     * Checks if a permission is concedido.
     */
    fun isGranted(permission: String): Boolean {
        return state.isGranted(permission)
    }
    
    /**
     * Sets a permission state.
     */
    fun setGranted(permission: String, granted: Boolean) {
        state.setGranted(permission, granted)
        notifier.notifyChanged(permission, granted)
    }
}

data class PermissionStateConfig(
    val showExplanation: Boolean = true,
    val showSettingsButton: Boolean = true
)

enum class PermissionResult {
    GRANTED,
    DENIED,
    DENIED_FOREVER
}
```

### PermissionStateRenderer

```kotlin
class PermissionStateRenderer {
    
    @Composable
    fun Render(permission: String, config: PermissionStateConfig?) {
        val showExplanation = config?.showExplanation ?: true
        val showSettingsButton = config?.showSettingsButton ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = getPermissionIcon(permission),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = getPermissionTitle(permission),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Explanation
            if (showExplanation) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = getPermissionExplanation(permission),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // solicitud Action
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { /* Request permission */ }
            ) {
                Text("Grant permission")
            }
            
            // Button of configuration
            if (showSettingsButton) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { /* Open configuration */ }
                ) {
                    Text("Open settings")
                }
            }
        }
    }
    
    private fun getPermissionIcon(permission: String): ImageVector {
        return when (permission) {
            "camera" -> Icons.Default.CameraAlt
            "location" -> Icons.Default.LocationOn
            "storage" -> Icons.Default.Folder
            "microphone" -> Icons.Default.Mic
            "contacts" -> Icons.Default.Contacts
            else -> Icons.Default.Lock
        }
    }
    
    private fun getPermissionTitle(permission: String): String {
        return when (permission) {
            "camera" -> "Camera permission"
            "location" -> "Location permission"
            "storage" -> "Storage permission"
            "microphone" -> "Microphone permission"
            "contacts" -> "Contacts permission"
            else -> "Required permission"
        }
    }
    
    private fun getPermissionExplanation(permission: String): String {
        return when (permission) {
            "camera" -> "We need camera access to take photos and videos."
            "location" -> "We need access to your location to show nearby content."
            "storage" -> "We need storage access to save files."
            "microphone" -> "We need microphone access to record audio."
            "contacts" -> "We need access to your contacts to share content."
            else -> "We need this permission to work properly."
        }
    }
}
```

### PermissionState

```kotlin
class PermissionState {
    private val grantedPermissions = mutableSetOf<String>()
    
    fun setGranted(permission: String, granted: Boolean) {
        if (granted) {
            grantedPermissions.add(permission)
        } else {
            grantedPermissions.remove(permission)
        }
    }
    
    fun isGranted(permission: String): Boolean {
        return grantedPermissions.contains(permission)
    }
}
```

### PermissionRequester

```kotlin
class PermissionRequester(
    private val context: Context
) {
    suspend fun request(permission: String): PermissionResult {
        // Request permission
        return PermissionResult.GRANTED
    }
}
```

### PermissionStateNotifier

```kotlin
class PermissionStateNotifier {
    
    fun notifyChanged(permission: String, granted: Boolean) {
        // Notify permission change
    }
}
```

## UI integration

```kotlin
@Composable
fun PermissionStateScreen(
    viewModel: PermissionStateViewModel = koinViewModel()
) {
    val permission by viewModel.permission.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppPermissionState.Render(permission, config)
}
```

## Error handling

```kotlin
sealed class PermissionStateException(message: String) : Exception(message) {
    class InvalidPermission(message: String) : PermissionStateException(message)
    class RequestFailed(message: String) : PermissionStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Solicitud:** sistema Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **permission validation** - permission valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppPermissionState`
2. Implement `PermissionStateRenderer`
3. Implement `PermissionState`
4. Implement `PermissionRequester`
5. Implement `PermissionStateNotifier`
6. Tests unitarios
