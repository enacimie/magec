# Diseño: MiniAppImage

## Visión general

El MiniAppImage es el componente que gestiona las imágenes de las mini-apps. Proporciona renderizado de imágenes con diferentes modos de ajuste y placeholder.

## Responsabilidades

1. **Renderizar** imágenes definidas en YAML
2. **Cargar** imágenes desde URL
3. **Aplicar** modos de ajuste
4. **Manejar** errores de carga

## Arquitectura

```
MiniAppImage
├── ImageRenderer (renderizador de imágenes)
├── ImageLoader (cargador de imágenes)
├── ImagePlaceholderManager (gestor de placeholder)
└── ImageErrorHandler (manejador de errores)
```

## Flujo de imagen

```
1. MiniAppImage.render(url, config)
   └── ImageRenderer.render(url, config)
       └── Cargar imagen
       └── Aplicar modo de ajuste
       └── Mostrar placeholder si está cargando
       └── Mostrar error si falla
       └── Retornar ImageView
   
2. MiniAppImage.load(url)
   └── ImageLoader.load(url)
       └── Descargar imagen
       └── Cachear imagen
       └── Retornar ImageBitmap
```

## Componentes

### MiniAppImage

```kotlin
class MiniAppImage(
    private val renderer: ImageRenderer,
    private val loader: ImageLoader,
    private val placeholderManager: ImagePlaceholderManager,
    private val errorHandler: ImageErrorHandler
) {
    /**
     * Renderiza una imagen.
     */
    @Composable
    fun Render(url: String, config: ImageConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Carga una imagen.
     */
    suspend fun load(url: String): ImageBitmap? {
        return loader.load(url)
    }
    
    /**
     * Obtiene el placeholder.
     */
    fun getPlaceholder(): ImageVector {
        return placeholderManager.getPlaceholder()
    }
    
    /**
     * Maneja un error de carga.
     */
    fun handleError(error: String): String {
        return errorHandler.handle(error)
    }
}

data class ImageConfig(
    val contentScale: ContentScale = ContentScale.Crop,
    val modifier: Modifier = Modifier
)
```

### ImageRenderer

```kotlin
class ImageRenderer {
    
    @Composable
    fun Render(url: String, config: ImageConfig?) {
        var isLoading by remember { mutableStateOf(true) }
        var isError by remember { mutableStateOf(false) }
        var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        
        LaunchedEffect(url) {
            isLoading = true
            isError = false
            
            try {
                bitmap = loadImage(url)
            } catch (e: Exception) {
                isError = true
            } finally {
                isLoading = false
            }
        }
        
        Box(
            modifier = config?.modifier ?: Modifier,
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator()
                }
                isError -> {
                    Icon(
                        imageVector = Icons.Default.BrokenImage,
                        contentDescription = "Error loading image",
                        modifier = Modifier.size(48.dp)
                    )
                }
                bitmap != null -> {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = null,
                        contentScale = config?.contentScale ?: ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
    
    private suspend fun loadImage(url: String): ImageBitmap? {
        // Cargar imagen desde URL
        return null
    }
}
```

### ImageLoader

```kotlin
class ImageLoader(
    private val context: Context
) {
    private val cache = mutableMapOf<String, ImageBitmap>()
    
    suspend fun load(url: String): ImageBitmap? {
        // Verificar caché
        cache[url]?.let { return it }
        
        // Descargar imagen
        val bytes = httpClient.download(url)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        
        // Guardar en caché
        cache[url] = bitmap.asImageBitmap()
        
        return cache[url]
    }
    
    fun clearCache() {
        cache.clear()
    }
}
```

### ImagePlaceholderManager

```kotlin
class ImagePlaceholderManager {
    
    fun getPlaceholder(): ImageVector {
        return Icons.Default.Image
    }
    
    fun getErrorPlaceholder(): ImageVector {
        return Icons.Default.BrokenImage
    }
}
```

### ImageErrorHandler

```kotlin
class ImageErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("network") -> "Network error. Please check your connection."
            error.contains("not_found") -> "Image not found."
            error.contains("timeout") -> "Request timed out. Please try again."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ImageScreen(
    viewModel: ImageViewModel = koinViewModel()
) {
    val images by viewModel.images.collectAsState()
    
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp)
    ) {
        items(images) { image ->
            MiniAppImage.Render(image.url)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ImageException(message: String) : Exception(message) {
    class LoadFailed(message: String) : ImageException(message)
    class CacheFailed(message: String) : ImageException(message)
    class InvalidUrl(message: String) : ImageException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Carga:** < 100ms (con caché)
- **Caché:** < 50MB

### Optimizaciones

1. **Caché de imágenes** — imágenes en memoria
2. **Lazy loading** — cargar solo imágenes visibles
3. **Compresión** — imágenes comprimidas

## Seguridad

1. **Validación de URL** — URL válida
2. **Límite de tamaño** — imágenes < 5MB
3. **HTTPS** — solo conexiones seguras

## Próximos pasos

1. Implementar `MiniAppImage`
2. Implementar `ImageRenderer`
3. Implementar `ImageLoader`
4. Implementar `ImagePlaceholderManager`
5. Implementar `ImageErrorHandler`
6. Tests unitarios
