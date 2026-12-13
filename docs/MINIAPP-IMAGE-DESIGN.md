# Design: MiniAppImage

## Overview

The MiniAppImage manages the images for mini-apps. It provides rendered of images with different fit modes and placeholder.

## Responsibilities

1. **Render** images defined in YAML
2. **Load** images from URL
3. **Apply** fit modes
4. **Handle** loads errors

## Architecture

```
MiniAppImage
├── ImageRenderer (renderer of images)
├── ImageLoader (loader of images)
├── ImagePlaceholderManager (placeholder manager)
└── ImageErrorHandler (error handler)
```

## image Flow

```
1. MiniAppImage.render(url, config)
   └── ImageRenderer.render(url, config)
       └── Load image
       └── Apply fit mode
       └── Show placeholder if is loading
       └── Show error if fails
       └── Return ImageView
   
2. MiniAppImage.load(url)
   └── ImageLoader.load(url)
       └── Download image
       └── Cache image
       └── Return ImageBitmap
```

## Components

### MiniAppImage

```kotlin
class MiniAppImage(
    private val renderer: ImageRenderer,
    private val loader: ImageLoader,
    private val placeholderManager: ImagePlaceholderManager,
    private val errorHandler: ImageErrorHandler
) {
    /**
     * Renders an image.
     */
    @Composable
    fun Render(url: String, config: ImageConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Loads an image.
     */
    suspend fun load(url: String): ImageBitmap? {
        return loader.load(url)
    }
    
    /**
     * Returns the placeholder.
     */
    fun getPlaceholder(): ImageVector {
        return placeholderManager.getPlaceholder()
    }
    
    /**
     * Handles a loads error.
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
        // Load image from URL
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
        // Check cache
        cache[url]?.let { return it }
        
        // Download image
        val bytes = httpClient.download(url)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        
        // Save in cache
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

## UI integration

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

## Error handling

```kotlin
sealed class ImageException(message: String) : Exception(message) {
    class LoadFailed(message: String) : ImageException(message)
    class CacheFailed(message: String) : ImageException(message)
    class InvalidUrl(message: String) : ImageException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Loads:** < 100ms (with cache)
- **Cache:** < 50MB

### Optimizations

1. **Cache of images** - images in memory
2. **lazy loading** - load only images visibles
3. **Compression** - images comprimidas

## Security

1. **URL validation** - URL valid
2. **size limit** - images < 5MB
3. **HTTPS** - only conexiones safe

## Next steps

1. Implement `MiniAppImage`
2. Implement `ImageRenderer`
3. Implement `ImageLoader`
4. Implement `ImagePlaceholderManager`
5. Implement `ImageErrorHandler`
6. Tests unitarios
