# Diseño: MiniAppCamera

## Visión general

El MiniAppCamera es el componente que gestiona la cámara de las mini-apps. Proporciona captura de fotos y vídeos con controles personalizados.

## Responsabilidades

1. **Renderizar** vista de cámara definida en YAML
2. **Capturar** fotos y vídeos
3. **Gestionar** permisos de cámara
4. **Manejar** errores de cámara

## Arquitectura

```
MiniAppCamera
├── CameraRenderer (renderizador de cámara)
├── CameraController (gestor de cámara)
├── PermissionManager (gestor de permisos)
└── CameraErrorHandler (manejador de errores)
```

## Flujo de cámara

```
1. MiniAppCamera.render(config)
   └── CameraRenderer.render(config)
       └── Verificar permisos
       └── Inicializar cámara
       └── Mostrar vista previa
       └── Retornar CameraView
   
2. MiniAppCamera.capture()
   └── CameraController.capture()
       └── Capturar foto
       └── Guardar imagen
       └── Retornar ruta
   
3. MiniAppCamera.switchCamera()
   └── CameraController.switch()
       └── Cambiar cámara
       └── Actualizar vista previa
```

## Componentes

### MiniAppCamera

```kotlin
class MiniAppCamera(
    private val renderer: CameraRenderer,
    private val controller: CameraController,
    private val permissionManager: PermissionManager,
    private val errorHandler: CameraErrorHandler
) {
    /**
     * Renderiza la cámara.
     */
    @Composable
    fun Render(config: CameraConfig) {
        renderer.Render(config)
    }
    
    /**
     * Captura una foto.
     */
    suspend fun capture(): String? {
        return controller.capture()
    }
    
    /**
     * Cambia la cámara.
     */
    fun switchCamera() {
        controller.switch()
    }
    
    /**
     * Verifica si tiene permisos.
     */
    fun hasPermissions(): Boolean {
        return permissionManager.hasPermissions()
    }
    
    /**
     * Solicita permisos.
     */
    suspend fun requestPermissions(): Boolean {
        return permissionManager.requestPermissions()
    }
    
    /**
     * Maneja un error de cámara.
     */
    fun handleError(error: String): String {
        return errorHandler.handle(error)
    }
}

data class CameraConfig(
    val facing: CameraFacing = CameraFacing.BACK,
    val flash: Boolean = false,
    val showControls: Boolean = true
)

enum class CameraFacing {
    FRONT,
    BACK
}
```

### CameraRenderer

```kotlin
class CameraRenderer {
    
    @Composable
    fun Render(config: CameraConfig) {
        var hasPermissions by remember { mutableStateOf(false) }
        var isError by remember { mutableStateOf(false) }
        
        LaunchedEffect(Unit) {
            hasPermissions = checkPermissions()
        }
        
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                !hasPermissions -> {
                    // Solicitar permisos
                    Button(
                        onClick = { /* Solicitar permisos */ }
                    ) {
                        Text("Grant camera permissions")
                    }
                }
                isError -> {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Camera error",
                        modifier = Modifier.size(48.dp)
                    )
                }
                else -> {
                    // Renderizar vista previa de cámara
                    AndroidView(
                        factory = { context ->
                            PreviewView(context).apply {
                                // Configurar vista previa
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    
                    // Controles
                    if (config.showControls) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            IconButton(
                                onClick = { /* Cambiar cámara */ }
                            ) {
                                Icon(Icons.Default.Cameraswitch, "Switch camera")
                            }
                            
                            FloatingActionButton(
                                onClick = { /* Capturar */ }
                            ) {
                                Icon(Icons.Default.Camera, "Capture")
                            }
                            
                            IconButton(
                                onClick = { /* Flash */ }
                            ) {
                                Icon(Icons.Default.FlashOn, "Flash")
                            }
                        }
                    }
                }
            }
        }
    }
    
    private fun checkPermissions(): Boolean {
        // Verificar permisos de cámara
        return true
    }
}
```

### CameraController

```kotlin
class CameraController {
    private var facing = CameraFacing.BACK
    
    fun capture(): String? {
        // Capturar foto
        return null
    }
    
    fun switch() {
        facing = if (facing == CameraFacing.BACK) CameraFacing.FRONT else CameraFacing.BACK
    }
    
    fun getFacing(): CameraFacing {
        return facing
    }
}
```

### PermissionManager

```kotlin
class PermissionManager(
    private val context: Context
) {
    fun hasPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    suspend fun requestPermissions(): Boolean {
        // Solicitar permisos de cámara
        return true
    }
}
```

### CameraErrorHandler

```kotlin
class CameraErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("permission") -> "Camera permission denied."
            error.contains("hardware") -> "Camera not available."
            error.contains("storage") -> "Not enough storage space."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun CameraScreen(
    viewModel: CameraViewModel = koinViewModel()
) {
    val hasPermissions by viewModel.hasPermissions.collectAsState()
    
    if (hasPermissions) {
        MiniAppCamera.Render(CameraConfig())
    } else {
        Button(
            onClick = { viewModel.requestPermissions() }
        ) {
            Text("Grant camera permissions")
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class CameraException(message: String) : Exception(message) {
    class PermissionDenied(message: String) : CameraException(message)
    class HardwareError(message: String) : CameraException(message)
    class StorageError(message: String) : CameraException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 500ms
- **Captura:** < 1s
- **Cambio de cámara:** < 200ms

### Optimizaciones

1. **Caché de permisos** — permisos en memoria
2. **Vista previa eficiente** — vista previa optimizada
3. **Captura asíncrona** — captura en segundo plano

## Seguridad

1. **Validación de permisos** — permisos válidos
2. **Almacenamiento seguro** — imágenes cifradas
3. **Límite de tamaño** — imágenes < 10MB

## Próximos pasos

1. Implementar `MiniAppCamera`
2. Implementar `CameraRenderer`
3. Implementar `CameraController`
4. Implementar `PermissionManager`
5. Implementar `CameraErrorHandler`
6. Tests unitarios
