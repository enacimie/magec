# Diseño: MiniAppPermission

## Visión general

El MiniAppPermission es el componente que gestiona los permisos de las mini-apps. Verifica que las mini-apps tengan los permisos necesarios para funcionar y gestiona las solicitudes de permisos.

## Responsabilidades

1. **Verificar** permisos de mini-apps
2. **Solicitar** permisos al usuario
3. **Gestionar** el estado de permisos
4. **Notificar** cambios de permisos

## Arquitectura

```
MiniAppPermission
├── PermissionChecker (verificador de permisos)
├── PermissionRequester (solicitador de permisos)
├── PermissionState (estado de permisos)
└── PermissionNotifier (notificador de permisos)
```

## Flujo de permisos

```
1. MiniAppPermission.check(miniAppId, permission)
   └── PermissionChecker.check(miniAppId, permission)
       └── Verificar si el permiso está concedido
       └── Retornar Boolean
   
2. MiniAppPermission.request(miniAppId, permission)
   └── PermissionRequester.request(miniAppId, permission)
       └── Mostrar diálogo al usuario
       └── Retornar PermissionResult
   
3. MiniAppPermission.grant(miniAppId, permission)
   └── Guardar permiso concedido
   └── Notificar a observadores
```

## Componentes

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
     * Verifica si una mini-app tiene un permiso.
     */
    fun check(miniAppId: String, permission: String): Boolean {
        return checker.check(miniAppId, permission)
    }
    
    /**
     * Solicita un permiso al usuario.
     */
    suspend fun request(miniAppId: String, permission: String): PermissionResult {
        return requester.request(miniAppId, permission)
    }
    
    /**
     * Concede un permiso.
     */
    fun grant(miniAppId: String, permission: String) {
        state.grant(miniAppId, permission)
        notifier.notifyGranted(miniAppId, permission)
    }
    
    /**
     * Revoca un permiso.
     */
    fun revoke(miniAppId: String, permission: String) {
        state.revoke(miniAppId, permission)
        notifier.notifyRevoked(miniAppId, permission)
    }
    
    /**
     * Obtiene los permisos de una mini-app.
     */
    fun getPermissions(miniAppId: String): Set<String> {
        return state.get(miniAppId)
    }
    
    /**
     * Verifica si una mini-app tiene todos los permisos necesarios.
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
        // Solicitar permiso de ubicación
        return PermissionResult.Granted
    }
    
    private suspend fun requestCameraPermission(): PermissionResult {
        // Solicitar permiso de cámara
        return PermissionResult.Granted
    }
    
    private suspend fun requestStoragePermission(): PermissionResult {
        // Solicitar permiso de almacenamiento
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
        // Notificar permiso concedido
    }
    
    fun notifyRevoked(miniAppId: String, permission: String) {
        // Notificar permiso revocado
    }
    
    fun notifyDenied(miniAppId: String, permission: String) {
        // Notificar permiso denegado
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class PermissionException(message: String) : Exception(message) {
    class PermissionDenied(message: String) : PermissionException(message)
    class RequestFailed(message: String) : PermissionException(message)
    class InvalidPermission(message: String) : PermissionException(message)
}
```

## Rendimiento

### Objetivos

- **Verificación:** < 5ms
- **Solicitud:** < 100ms
- **Notificación:** < 10ms

### Optimizaciones

1. **Caché de permisos** — permisos en memoria
2. **Verificación incremental** — verificar solo cambios
3. **Solicitud asíncrona** — no bloquear UI

## Seguridad

1. **Principio de mínimo privilegio** — solo permisos necesarios
2. **Validación de permisos** — permisos válidos
3. **Auditoría** — registro de cambios de permisos
4. **Revocación** — permitir revocar permisos

## Próximos pasos

1. Implementar `MiniAppPermission`
2. Implementar `PermissionChecker`
3. Implementar `PermissionRequester`
4. Implementar `PermissionState`
5. Implementar `PermissionNotifier`
6. Tests unitarios
