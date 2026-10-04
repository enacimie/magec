# Diseño: MiniAppFont

## Visión general

El MiniAppFont es el componente que gestiona las fuentes de las mini-apps. Permite que las mini-apps definan y usen fuentes personalizadas, con caché y carga bajo demanda.

## Responsabilidades

1. **Cargar** fuentes desde mini-apps
2. **Cachear** fuentes para mejor rendimiento
3. **Aplicar** fuentes a la UI
4. **Gestionar** el caché de fuentes

## Arquitectura

```
MiniAppFont
├── FontLoader (cargador de fuentes)
├── FontCache (caché de fuentes)
├── FontApplier (aplicador de fuentes)
└── FontManager (gestor de fuentes)
```

## Flujo de fuente

```
1. MiniAppFont.load(url)
   └── FontLoader.load(url)
       └── Verificar caché
       └── Si está en caché: retornar
       └── Si no: descargar
       └── Guardar en caché
       └── Retornar Font
   
2. MiniAppFont.apply(font)
   └── FontApplier.apply(font)
       └── Aplicar a MaterialTheme
```

## Componentes

### MiniAppFont

```kotlin
class MiniAppFont(
    private val context: Context,
    private val loader: FontLoader,
    private val cache: FontCache,
    private val applier: FontApplier
) {
    /**
     * Carga una fuente.
     */
    suspend fun load(url: String): FontFamily {
        return loader.load(url)
    }
    
    /**
     * Aplica una fuente.
     */
    @Composable
    fun Apply(fontFamily: FontFamily?, content: @Composable () -> Unit) {
        applier.Apply(fontFamily, content)
    }
    
    /**
     * Limpia el caché de fuentes.
     */
    fun clearCache() {
        cache.clear()
    }
}
```

### FontLoader

```kotlin
class FontLoader(
    private val context: Context,
    private val cache: FontCache
) {
    suspend fun load(url: String): FontFamily {
        // Verificar caché
        cache.get(url)?.let { return it }
        
        // Descargar fuente
        val bytes = httpClient.download(url)
        val typeface = Typeface.createFromByteArray(bytes)
        val fontFamily = FontFamily(typeface)
        
        // Guardar en caché
        cache.put(url, fontFamily)
        
        return fontFamily
    }
}
```

### FontCache

```kotlin
class FontCache(
    private val context: Context,
    private val maxSize: Long = 10 * 1024 * 1024 // 10MB
) {
    private val cacheDir = File(context.cacheDir, "miniapp_fonts")
    
    init {
        cacheDir.mkdirs()
    }
    
    fun get(url: String): FontFamily? {
        val file = File(cacheDir, url.hashCode().toString())
        if (!file.exists()) return null
        
        return try {
            val typeface = Typeface.createFromFile(file)
            FontFamily(typeface)
        } catch (e: Exception) {
            null
        }
    }
    
    fun put(url: String, fontFamily: FontFamily) {
        // Guardar fuente
    }
    
    fun clear() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }
}
```

### FontApplier

```kotlin
class FontApplier {
    
    @Composable
    fun Apply(fontFamily: FontFamily?, content: @Composable () -> Unit) {
        MaterialTheme(
            typography = if (fontFamily != null) {
                Typography(
                    // Aplicar fuente personalizada
                )
            } else {
                Typography()
            },
            content = content
        )
    }
}
```

## Integración con UI

```kotlin
@Composable
fun FontScreen(
    viewModel: FontViewModel = koinViewModel()
) {
    val fonts by viewModel.fonts.collectAsState()
    
    LazyColumn {
        items(fonts, key = { it }) { font ->
            FontCard(font = font)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class FontException(message: String) : Exception(message) {
    class LoadFailed(message: String) : FontException(message)
    class CacheFailed(message: String) : FontException(message)
    class InvalidFont(message: String) : FontException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 100ms (con caché)
- **Aplicación:** < 5ms
- **Caché:** < 10MB

### Optimizaciones

1. **Caché LRU** — fuentes frecuentes en memoria
2. **Carga bajo demanda** — cargar solo cuando se necesita
3. **Compresión** — fuentes comprimidas

## Seguridad

1. **Validación de URL** — solo URLs válidas
2. **Límite de tamaño** — fuentes < 1MB
3. **Sandbox** — las mini-apps no pueden acceder a fuentes de otras mini-apps

## Próximos pasos

1. Implementar `MiniAppFont`
2. Implementar `FontLoader`
3. Implementar `FontCache`
4. Implementar `FontApplier`
5. Tests unitarios
