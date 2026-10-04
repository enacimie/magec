# Diseño: MiniAppImage

## Visión general

El MiniAppImage es el componente que gestiona las imágenes de las mini-apps. Proporciona carga, caché y visualización de imágenes optimizada para mini-apps.

## Responsabilidades

1. **Cargar** imágenes desde mini-apps
2. **Cachear** imágenes para mejor rendimiento
3. **Mostrar** imágenes en la UI
4. **Gestionar** el caché de imágenes

## Arquitectura

```
MiniAppImage
├── ImageLoader (cargador de imágenes)
├── ImageCache (caché de imágenes)
├── ImageDisplay (visualizador de imágenes)
└── ImageManager (gestor de imágenes)
```

## Flujo de imagen

```
1. MiniAppImage.load(url)
   └── ImageLoader.load(url)
       └── Verificar caché
       └── Si está en caché: retornar
       └── Si no: descargar
       └── Guardar en caché
       └── Retornar imagen
   
2. MiniAppImage.display(url)
   └── ImageDisplay.display(url)
       └── Mostrar placeholder
       └── Cargar imagen
       └── Mostrar imagen
```

## Componentes

### MiniAppImage

```kotlin
class MiniAppImage(
    private val context: Context,
    private val loader: ImageLoader,
    private val cache: ImageCache,
    private val display: ImageDisplay
) {
    /**
     * Carga una imagen.
     */
    suspend fun load(url: String): ImageBitmap? {
        return loader.load(url)
    }
    
    /**
     * Muestra una imagen.
     */
    @Composable
    fun Display(
        url: String,
        contentDescription: String?,
        modifier: Modifier = Modifier
    ) {
        display.Display(url, contentDescription, modifier)
    }
    
    /**
     * Limpia el caché de imágenes.
     */
    fun clearCache() {
        cache.clear()
    }
    
    /**
     * Obtiene el tamaño del caché.
     */
    fun getCacheSize(): Long {
        return cache.getSize()
    }
}
```

### ImageLoader

```kotlin
class ImageLoader(
    private val context: Context,
    private val cache: ImageCache
) {
    suspend fun load(url: String): ImageBitmap? {
        // Verificar caché
        cache.get(url)?.let { return it }
        
        // Descargar imagen
        val bytes = httpClient.download(url)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        
        // Guardar en caché
        cache.put(url, bitmap)
        
        return bitmap
    }
}
```

### ImageCache

```kotlin
class ImageCache(
    private val context: Context,
    private val maxSize: Long = 50 * 1024 * 1024 // 50MB
) {
    private val cacheDir = File(context.cacheDir, "miniapp_images")
    
    init {
        cacheDir.mkdirs()
    }
    
    fun get(url: String): ImageBitmap? {
        val file = File(cacheDir, url.hashCode().toString())
        if (!file.exists()) return null
        
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            null
        }
    }
    
    fun put(url: String, bitmap: ImageBitmap) {
        val file = File(cacheDir, url.hashCode().toString())
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        
        cleanup()
    }
    
    fun clear() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }
    
    fun getSize(): Long {
        return cacheDir.listFiles()?.sumOf { it.length() } ?: 0
    }
    
    private fun cleanup() {
        val files = cacheDir.listFiles() ?: return
        val totalSize = files.sumOf { it.length() }
        
        if (totalSize > maxSize) {
            files.sortedBy { it.lastModified() }
                .takeWhile { totalSize - it.length() > maxSize }
                .forEach { it.delete() }
        }
    }
}
```

### ImageDisplay

```kotlin
class ImageDisplay {
    
    @Composable
    fun Display(
        url: String,
        contentDescription: String?,
        modifier: Modifier = Modifier
    ) {
        var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
        var isLoading by remember(url) { mutableStateOf(true) }
        
        LaunchedEffect(url) {
            isLoading = true
            bitmap = loadImage(url)
            isLoading = false
        }
        
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator()
            } else {
                bitmap?.let {
                    Image(
                        bitmap = it,
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
    
    private suspend fun loadImage(url: String): ImageBitmap? {
        // Cargar imagen
        return null
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ImageScreen(
    viewModel: ImageViewModel = koinViewModel()
) {
    val cacheSize by viewModel.cacheSize.collectAsState()
    
    Column {
        Text(
            text = "Caché de imágenes: ${formatSize(cacheSize)}",
            style = MaterialTheme.typography.bodyMedium
        )
        
        Button(
            onClick = { viewModel.clearCache() }
        ) {
            Text("Limpiar caché de imágenes")
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ImageException(message: String) : Exception(message) {
    class LoadFailed(message: String) : ImageException(message)
    class CacheFailed(message: String) : ImageException(message)
    class InvalidImage(message: String) : ImageException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 100ms (con caché)
- **Visualización:** < 16ms
- **Caché:** < 50MB

### Optimizaciones

1. **Caché LRU** — imágenes frecuentes en memoria
2. **Compresión** — PNG para calidad
3. **Lazy loading** — cargar solo cuando se necesita

## Seguridad

1. **Validación de URL** — solo URLs válidas
2. **Límite de tamaño** — imágenes < 5MB
3. **Sandbox** — las mini-apps no pueden acceder a imágenes de otras mini-apps

## Próximos pasos

1. Implementar `MiniAppImage`
2. Implementar `ImageLoader`
3. Implementar `ImageCache`
4. Implementar `ImageDisplay`
5. Tests unitarios
