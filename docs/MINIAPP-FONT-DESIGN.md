# Design: MiniAppFont

## Overview

The MiniAppFont component manages mini-app fonts. It lets mini-apps define and use custom fonts, with caching and on-demand loading.

## Responsibilities

1. **Load** fonts from mini-apps
2. **Cache** fonts for better performance
3. **Apply** fonts to the UI
4. **Manage** the fonts cache

## Architecture

```
MiniAppFont
├── FontLoader (fonts loader)
├── FontCache (fonts cache)
├── FontApplier (fonts aplicador)
└── FontManager (font manager)
```

## font Flow

```
1. MiniAppFont.load(url)
   └── FontLoader.load(url)
       └── Check cache
       └── If is in cache: return
       └── If no: download
       └── Save in cache
       └── Return Font
   
2. MiniAppFont.apply(font)
   └── FontApplier.apply(font)
       └── Apply to MaterialTheme
```

## Components

### MiniAppFont

```kotlin
class MiniAppFont(
    private val context: Context,
    private val loader: FontLoader,
    private val cache: FontCache,
    private val applier: FontApplier
) {
    /**
     * Loads a font.
     */
    suspend fun load(url: String): FontFamily {
        return loader.load(url)
    }
    
    /**
     * Applies a font.
     */
    @Composable
    fun Apply(fontFamily: FontFamily?, content: @Composable () -> Unit) {
        applier.Apply(fontFamily, content)
    }
    
    /**
     * Clears the fonts cache.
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
        // Check cache
        cache.get(url)?.let { return it }
        
        // Download font
        val bytes = httpClient.download(url)
        val typeface = Typeface.createFromByteArray(bytes)
        val fontFamily = FontFamily(typeface)
        
        // Save in cache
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
        // Save font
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
                    // Apply font custom
                )
            } else {
                Typography()
            },
            content = content
        )
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class FontException(message: String) : Exception(message) {
    class LoadFailed(message: String) : FontException(message)
    class CacheFailed(message: String) : FontException(message)
    class InvalidFont(message: String) : FontException(message)
}
```

## Performance

### Objetivos

- **Loads:** < 100ms (with cache)
- **App:** < 5ms
- **Cache:** < 10MB

### Optimizations

1. **Cache LRU** - fonts frecuentes in memory
2. **Loads low demanda** - load only when to needs
3. **Compression** - fonts comprimidas

## Security

1. **URL validation** - only URLs valid
2. **size limit** - fonts < 1MB
3. **Sandbox** - the mini-apps cannot access other mini-apps' fonts

## Next steps

1. Implement `MiniAppFont`
2. Implement `FontLoader`
3. Implement `FontCache`
4. Implement `FontApplier`
5. Tests unitarios
