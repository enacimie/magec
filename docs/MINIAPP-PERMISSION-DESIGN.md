# Design: MiniAppPermission

## Overview

The MiniAppPermission component manages mini-app permissions. It verifies that mini-apps have the permissions they need to run and manages permission requests.

## Responsibilities

1. **Check** permissions of mini-apps
2. **Request** permissions from the user
3. **Manage** the state permissions
4. **Notify** changes permissions

## Architecture

```
MiniAppPermission
├── PermissionChecker (checker permissions)
├── PermissionRequester (solicitador permissions)
├── PermissionState (state permissions)
└── PermissionNotifier (notifier permissions)
```

## Flow permissions

```
1. MiniAppPermission.check(miniAppId, permission)
   └── PermissionChecker.check(miniAppId, permission)
       └── Check if the permission is concedido
       └── Return Boolean
   
2. MiniAppPermission.request(miniAppId, permission)
   └── PermissionRequester.request(miniAppId, permission)
       └── Show dialog from the user
       └── Return PermissionResult
   
3. MiniAppPermission.grant(miniAppId, permission)
   └── Save permission concedido
   └── Notify to observadores
```

## Components

### MiniAppPermission

```kotlin
class MiniAppPermission(
    private val context: Context,
    private val checker: PermissionChecker,
    private val requester: PermissionRequester,
    private val state: PermissionState,
    private val notifier: PermissionNotifier
) {
    /**
     * Checks if a mini-app has a permission.
     */
    fun check(miniAppId: String, permission: String): Boolean {
        return checker.check(miniAppId, permission)
    }
    
    /**
     * Requests a permission from the user.
     */
    suspend fun request(miniAppId: String, permission: String): PermissionResult {
        return requester.request(miniAppId, permission)
    }
    
    /**
     * Concede a permission.
     */
    fun grant(miniAppId: String, permission: String) {
        state.grant(miniAppId, permission)
        notifier.notifyGranted(miniAppId, permission)
    }
    
    /**
     * Revoca a permission.
     */
    fun revoke(miniAppId: String, permission: String) {
        state.revoke(miniAppId, permission)
        notifier.notifyRevoked(miniAppId, permission)
    }
    
    /**
     * Returns the permissions of the mini-app.
     */
    fun getPermissions(miniAppId: String): Set<String> {
        return state.get(miniAppId)
    }
    
    /**
     * Checks if a mini-app has all the permissions needed.
     */
    fun hasAllPermissions(miniAppId: String, permissions: Set<String>): Boolean {
        return permissions.all { check(miniAppId, it) }
    }
}
```

### PermissionChecker

```kotlin
class PermissionChecker(
    private val context: Context
) {
    fun check(miniAppId: String, permission: String): Boolean {
        return when (permission) {
            "internet" -> true // Siempre concedido
            "location" -> ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            "camera" -> ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            "storage" -> ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            else -> false
        }
    }
}
```

### PermissionRequester

```kotlin
class PermissionRequester(
    private val context: Context
) {
    suspend fun request(miniAppId: String, permission: String): PermissionResult {
        return when (permission) {
            "internet" -> PermissionResult.Granted
            "location" -> requestLocationPermission()
            "camera" -> requestCameraPermission()
            "storage" -> requestStoragePermission()
            else -> PermissionResult.Denied
        }
    }
    
    private suspend fun requestLocationPermission(): PermissionResult {
        // Request location permission
        return PermissionResult.Granted
    }
    
    private suspend fun requestCameraPermission(): PermissionResult {
        // Request permission camera
        return PermissionResult.Granted
    }
    
    private suspend fun requestStoragePermission(): PermissionResult {
        // Request storage permission
        return PermissionResult.Granted
    }
}

enum class PermissionResult {
    Granted,
    Denied,
    AskAgain
}
```

### PermissionState

```kotlin
class PermissionState(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_permissions", Context.MODE_PRIVATE)
    
    fun get(miniAppId: String): Set<String> {
        val json = prefs.getString("permissions_$miniAppId", "[]") ?: "[]"
        return gson.fromJson(json, Array<String>::class.java).toSet()
    }
    
    fun grant(miniAppId: String, permission: String) {
        val permissions = get(miniAppId).toMutableSet()
        permissions.add(permission)
        save(miniAppId, permissions)
    }
    
    fun revoke(miniAppId: String, permission: String) {
        val permissions = get(miniAppId).toMutableSet()
        permissions.remove(permission)
        save(miniAppId, permissions)
    }
    
    fun clear(miniAppId: String) {
        prefs.edit().remove("permissions_$miniAppId").apply()
    }
    
    private fun save(miniAppId: String, permissions: Set<String>) {
        val json = gson.toJson(permissions.toList())
        prefs.edit().putString("permissions_$miniAppId", json).apply()
    }
}
```

### PermissionNotifier

```kotlin
class PermissionNotifier {
    
    fun notifyGranted(miniAppId: String, permission: String) {
        // Notify permission concedido
    }
    
    fun notifyRevoked(miniAppId: String, permission: String) {
        // Notify permission revocado
    }
    
    fun notifyDenied(miniAppId: String, permission: String) {
        // Notify permission denegado
    }
}
```

## UI integration

```kotlin
@Composable
fun PermissionScreen(
    viewModel: PermissionViewModel = koinViewModel()
) {
    val permissions by viewModel.permissions.collectAsState()
    
    LazyColumn {
        items(permissions.entries.toList(), key = { it.key }) { (miniAppId, perms) ->
            PermissionCard(
                miniAppId = miniAppId,
                permissions = perms,
                onRequest = { viewModel.request(miniAppId, it) },
                onRevoke = { viewModel.revoke(miniAppId, it) }
            )
        }
    }
}
```

## Error handling

```kotlin
sealed class PermissionException(message: String) : Exception(message) {
    class PermissionDenied(message: String) : PermissionException(message)
    class RequestFailed(message: String) : PermissionException(message)
    class InvalidPermission(message: String) : PermissionException(message)
}
```

## Performance

### Objetivos

- **Verification:** < 5ms
- **Solicitud:** < 100ms
- **Notification:** < 10ms

### Optimizations

1. **Cache permissions** - permissions in memory
2. **incremental verification** - check only changes
3. **asynchronous solicitud** - do not block the UI

## Security

1. **minimum principio privilegio** - only permissions needed
2. **Validation permissions** - permissions valid
3. **Audit** - changes record permissions
4. **Revocation** - allow revoking permissions

## Next steps

1. Implement `MiniAppPermission`
2. Implement `PermissionChecker`
3. Implement `PermissionRequester`
4. Implement `PermissionState`
5. Implement `PermissionNotifier`
6. Tests unitarios
