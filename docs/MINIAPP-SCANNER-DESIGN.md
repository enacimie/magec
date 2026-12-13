# Design: MiniAppScanner

## Overview

The MiniAppScanner component manages mini-app scanners. It provides barcode and QR scanning with a camera preview.

## Responsibilities

1. **Render** scanner view defined in YAML
2. **Scan** barcodes and QR codes
3. **Manage** permissions camera
4. **Handle** escaneo errors

## Architecture

```
MiniAppScanner
├── ScannerRenderer (scanner renderer)
├── ScannerController (escaneo manager)
├── PermissionManager (manager permissions)
└── ScannerErrorHandler (error handler)
```

## scanner Flow

```
1. MiniAppScanner.render(config)
   └── ScannerRenderer.render(config)
       └── Check permissions
       └── Inicializar scanner
       └── Show preview
       └── Return ScannerView
   
2. MiniAppScanner.startScan()
   └── ScannerController.start()
       └── Start escaneo
       └── Return Boolean
   
3. MiniAppScanner.stopScan()
   └── ScannerController.stop()
       └── Stop escaneo
       └── Return Boolean
```

## Components

### MiniAppScanner

```kotlin
class MiniAppScanner(
    private val renderer: ScannerRenderer,
    private val controller: ScannerController,
    private val permissionManager: PermissionManager,
    private val errorHandler: ScannerErrorHandler
) {
    /**
     * Renders a scanner.
     */
    @Composable
    fun Render(config: ScannerConfig) {
        renderer.Render(config)
    }
    
    /**
     * Starts the escaneo.
     */
    fun startScan(): Boolean {
        return controller.start()
    }
    
    /**
     * Stops the escaneo.
     */
    fun stopScan(): Boolean {
        return controller.stop()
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
     * Handles an escaneo error.
     */
    fun handleError(error: String): String {
        return errorHandler.handle(error)
    }
}

data class ScannerConfig(
    val scanTypes: List<ScanType> = listOf(ScanType.QR_CODE),
    val showViewfinder: Boolean = true,
    val autoStart: Boolean = false
)

enum class ScanType {
    QR_CODE,
    BARCODE,
    DATA_MATRIX,
    PDF417
}
```

### ScannerRenderer

```kotlin
class ScannerRenderer {
    
    @Composable
    fun Render(config: ScannerConfig) {
        var hasPermissions by remember { mutableStateOf(false) }
        var isScanning by remember { mutableStateOf(false) }
        
        LaunchedEffect(Unit) {
            hasPermissions = checkPermissions()
        }
        
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                !hasPermissions -> {
                    Button(
                        onClick = { /* Request permissions */ }
                    ) {
                        Text("Grant camera permissions")
                    }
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
                    
                    // Viewfinder
                    if (config.showViewfinder) {
                        Box(
                            modifier = Modifier
                                .size(250.dp)
                                .border(2.dp, Color.White, RoundedCornerShape(8.dp))
                        )
                    }
                    
                    // Controls
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                    ) {
                        Button(
                            onClick = {
                                isScanning = !isScanning
                            }
                        ) {
                            Text(if (isScanning) "Stop" else "Start")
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

### ScannerController

```kotlin
class ScannerController {
    private var isScanning = false
    
    fun start(): Boolean {
        isScanning = true
        return true
    }
    
    fun stop(): Boolean {
        isScanning = false
        return true
    }
    
    fun isScanning(): Boolean {
        return isScanning
    }
    
    fun onScanResult(result: String) {
        // Handle escaneo result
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

### ScannerErrorHandler

```kotlin
class ScannerErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("permission") -> "Camera permission denied."
            error.contains("hardware") -> "Scanner not available."
            error.contains("light") -> "Poor lighting conditions."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## UI integration

```kotlin
@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel = koinViewModel()
) {
    val hasPermissions by viewModel.hasPermissions.collectAsState()
    
    if (hasPermissions) {
        MiniAppScanner.Render(ScannerConfig())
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
sealed class ScannerException(message: String) : Exception(message) {
    class PermissionDenied(message: String) : ScannerException(message)
    class HardwareError(message: String) : ScannerException(message)
    class ScanFailed(message: String) : ScannerException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 500ms
- **Escaneo:** < 100ms
- **Detection:** < 50ms

### Optimizations

1. **Cache permissions** - permissions in memory
2. **efficient escaneo** - escaneo optimized
3. **fast detection** - detection optimized

## Security

1. **Validation permissions** - permissions valid
2. **code validation** - code valid
3. **size limit** - code < 1KB

## Next steps

1. Implement `MiniAppScanner`
2. Implement `ScannerRenderer`
3. Implement `ScannerController`
4. Implement `PermissionManager`
5. Implement `ScannerErrorHandler`
6. Tests unitarios
