# Diseño: MiniAppScanner

## Visión general

El MiniAppScanner es el componente que gestiona los escáneres de las mini-apps. Proporciona escaneo de códigos de barras y QR con vista previa de cámara.

## Responsabilidades

1. **Renderizar** vista de escáner definida en YAML
2. **Escanear** códigos de barras y QR
3. **Gestionar** permisos de cámara
4. **Manejar** errores de escaneo

## Arquitectura

```
MiniAppScanner
├── ScannerRenderer (renderizador de escáner)
├── ScannerController (gestor de escaneo)
├── PermissionManager (gestor de permisos)
└── ScannerErrorHandler (manejador de errores)
```

## Flujo de escáner

```
1. MiniAppScanner.render(config)
   └── ScannerRenderer.render(config)
       └── Verificar permisos
       └── Inicializar escáner
       └── Mostrar vista previa
       └── Retornar ScannerView
   
2. MiniAppScanner.startScan()
   └── ScannerController.start()
       └── Iniciar escaneo
       └── Retornar Boolean
   
3. MiniAppScanner.stopScan()
   └── ScannerController.stop()
       └── Detener escaneo
       └── Retornar Boolean
```

## Componentes

### MiniAppScanner

```kotlin
class MiniAppScanner(
    private val renderer: ScannerRenderer,
    private val controller: ScannerController,
    private val permissionManager: PermissionManager,
    private val errorHandler: ScannerErrorHandler
) {
    /**
     * Renderiza un escáner.
     */
    @Composable
    fun Render(config: ScannerConfig) {
        renderer.Render(config)
    }
    
    /**
     * Inicia el escaneo.
     */
    fun startScan(): Boolean {
        return controller.start()
    }
    
    /**
     * Detiene el escaneo.
     */
    fun stopScan(): Boolean {
        return controller.stop()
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
     * Maneja un error de escaneo.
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
                        onClick = { /* Solicitar permisos */ }
                    ) {
                        Text("Grant camera permissions")
                    }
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
                    
                    // Viewfinder
                    if (config.showViewfinder) {
                        Box(
                            modifier = Modifier
                                .size(250.dp)
                                .border(2.dp, Color.White, RoundedCornerShape(8.dp))
                        )
                    }
                    
                    // Controles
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
        // Verificar permisos de cámara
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
        // Manejar resultado de escaneo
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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class ScannerException(message: String) : Exception(message) {
    class PermissionDenied(message: String) : ScannerException(message)
    class HardwareError(message: String) : ScannerException(message)
    class ScanFailed(message: String) : ScannerException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 500ms
- **Escaneo:** < 100ms
- **Detección:** < 50ms

### Optimizaciones

1. **Caché de permisos** — permisos en memoria
2. **Escaneo eficiente** — escaneo optimizado
3. **Detección rápida** — detección optimizada

## Seguridad

1. **Validación de permisos** — permisos válidos
2. **Validación de código** — código válido
3. **Límite de tamaño** — código < 1KB

## Próximos pasos

1. Implementar `MiniAppScanner`
2. Implementar `ScannerRenderer`
3. Implementar `ScannerController`
4. Implementar `PermissionManager`
5. Implementar `ScannerErrorHandler`
6. Tests unitarios
