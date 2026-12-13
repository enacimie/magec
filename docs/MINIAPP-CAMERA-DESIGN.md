# Design: MiniAppCamera

## Overview

The MiniAppCamera manages camera for mini-apps. It provides photos capture and videos with controls custom.

## Responsibilities

1. **Render** view camera defined in YAML
2. **Capture** photos and videos
3. **Manage** permissions camera
4. **Handle** errors camera

## Architecture

```
MiniAppCamera
├── CameraRenderer (renderer camera)
├── CameraController (manager camera)
├── PermissionManager (manager permissions)
└── CameraErrorHandler (error handler)
```

## Flow camera

```
1. MiniAppCamera.render(config)
   └── CameraRenderer.render(config)
       └── Check permissions
       └── Inicializar camera
       └── Show preview
       └── Return CameraView
   
2. MiniAppCamera.capture()
   └── CameraController.capture()
       └── Capture foto
       └── Save image
       └── Return ruta
   
3. MiniAppCamera.switchCamera()
   └── CameraController.switch()
       └── Change camera
       └── Update preview
```

## Components

### MiniAppCamera

```kotlin
class MiniAppCamera(
    private val renderer: CameraRenderer,
    private val controller: CameraController,
    private val permissionManager: PermissionManager,
    private val errorHandler: CameraErrorHandler
) {
    /**
     * Renders camera.
     */
    @Composable
    fun Render(config: CameraConfig) {
        renderer.Render(config)
    }
    
    /**
     * Capture a foto.
     */
    suspend fun capture(): String? {
        return controller.capture()
    }
    
    /**
     * Changes camera.
     */
    fun switchCamera() {
        controller.switch()
    }
    
    /**
     * Checks if has permissions.
     */
    fun hasPermissions(): Boolean {
        return permissionManager.hasPermissions()
    }
    
    /**
     * Requests permissions.
     */
    suspend fun requestPermissions(): Boolean {
        return permissionManager.requestPermissions()
    }
    
    /**
     * Handles an error camera.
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
                    // Request permissions
                    Button(
                        onClick = { /* Request permissions */ }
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
                    // Render preview camera
                    AndroidView(
                        factory = { context ->
                            PreviewView(context).apply {
                                // Configure preview
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    
                    // Controls
                    if (config.showControls) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            IconButton(
                                onClick = { /* Change camera */ }
                            ) {
                                Icon(Icons.Default.Cameraswitch, "Switch camera")
                            }
                            
                            FloatingActionButton(
                                onClick = { /* Capture */ }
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
        // Check permissions camera
        return true
    }
}
```

### CameraController

```kotlin
class CameraController {
    private var facing = CameraFacing.BACK
    
    fun capture(): String? {
        // Capture foto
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
        // Request permissions camera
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

## UI integration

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

## Error handling

```kotlin
sealed class CameraException(message: String) : Exception(message) {
    class PermissionDenied(message: String) : CameraException(message)
    class HardwareError(message: String) : CameraException(message)
    class StorageError(message: String) : CameraException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 500ms
- **Capture:** < 1s
- **Camera switch:** < 200ms

### Optimizations

1. **Cache permissions** - permissions in memory
2. **efficient preview** - preview optimized
3. **asynchronous capture** - capture in background

## Security

1. **Validation permissions** - permissions valid
2. **safe storage** - images cifradas
3. **size limit** - images < 10MB

## Next steps

1. Implement `MiniAppCamera`
2. Implement `CameraRenderer`
3. Implement `CameraController`
4. Implement `PermissionManager`
5. Implement `CameraErrorHandler`
6. Tests unitarios
