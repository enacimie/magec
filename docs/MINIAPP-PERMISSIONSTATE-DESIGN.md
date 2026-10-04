# Diseño: MiniAppPermissionState

## Visión general

El MiniAppPermissionState es el componente que gestiona los estados de permisos de las mini-apps. Proporciona solicitudes de permisos con explicaciones y acciones.

## Responsabilidades

1. **Renderizar** estados de permisos definidos en YAML
2. **Mostrar** solicitudes de permisos
3. **Gestionar** concesión de permisos
4. **Notificar** cambios de permisos

## Arquitectura

```
MiniAppPermissionState
├── PermissionStateRenderer (renderador de estados)
├── PermissionState (estado de permisos)
├── PermissionRequester (solicitador de permisos)
└── PermissionStateNotifier (notificador de estados)
```

## Flujo de estado de permisos

```
1. MiniAppPermissionState.render(permission, config)
   └── PermissionStateRenderer.render(permission, config)
       └── Mostrar icono de permiso
       └── Mostrar explicación
       └── Mostrar acción de solicitud
       └── Retornar PermissionStateView
   
2. MiniAppPermissionState.request(permission)
   └── PermissionRequester.request(permission)
       └── Solicitar permiso
       └── Retornar PermissionResult
```

## Componentes

### MiniAppPermissionState

```kotlin
class MiniAppPermissionState(
    private val renderer: PermissionStateRenderer,
    private val state: PermissionState,
    private val requester: PermissionRequester,
    private val notifier: PermissionStateNotifier
) {
    /**
     * Renderiza un estado de permiso.
     */
    @Composable
    fun Render(permission: String, config: PermissionStateConfig? = null) {
        renderer.Render(permission, config)
    }
    
    /**
     * Solicita un permiso.
     */
    suspend fun request(permission: String): PermissionResult {
        return requester.request(permission)
    }
    
    /**
     * Verifica si un permiso está concedido.
     */
    fun isGranted(permission: String): Boolean {
        return state.isGranted(permission)
    }
    
    /**
     * Establece el estado de un permiso.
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
            // Icono
            Icon(
                imageVector = getPermissionIcon(permission),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = getPermissionTitle(permission),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Explicación
            if (showExplanation) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = getPermissionExplanation(permission),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // Acción de solicitud
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { /* Solicitar permiso */ }
            ) {
                Text("Conceder permiso")
            }
            
            // Botón de configuración
            if (showSettingsButton) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { /* Abrir configuración */ }
                ) {
                    Text("Abrir configuración")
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
            "camera" -> "Permiso de cámara"
            "location" -> "Permiso de ubicación"
            "storage" -> "Permiso de almacenamiento"
            "microphone" -> "Permiso de micrófono"
            "contacts" -> "Permiso de contactos"
            else -> "Permiso requerido"
        }
    }
    
    private fun getPermissionExplanation(permission: String): String {
        return when (permission) {
            "camera" -> "Necesitamos acceso a la cámara para tomar fotos y vídeos."
            "location" -> "Necesitamos acceso a tu ubicación para mostrar contenido cercano."
            "storage" -> "Necesitamos acceso al almacenamiento para guardar archivos."
            "microphone" -> "Necesitamos acceso al micrófono para grabar audio."
            "contacts" -> "Necesitamos acceso a tus contactos para compartir contenido."
            else -> "Necesitamos este permiso para funcionar correctamente."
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
        // Solicitar permiso
        return PermissionResult.GRANTED
    }
}
```

### PermissionStateNotifier

```kotlin
class PermissionStateNotifier {
    
    fun notifyChanged(permission: String, granted: Boolean) {
        // Notificar cambio de permiso
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class PermissionStateException(message: String) : Exception(message) {
    class InvalidPermission(message: String) : PermissionStateException(message)
    class RequestFailed(message: String) : PermissionStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Solicitud:** Depende del sistema
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de permiso** — permiso válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppPermissionState`
2. Implementar `PermissionStateRenderer`
3. Implementar `PermissionState`
4. Implementar `PermissionRequester`
5. Implementar `PermissionStateNotifier`
6. Tests unitarios
