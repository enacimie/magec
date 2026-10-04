# Diseño: StoreService

## Visión general

El StoreService es el componente que se comunica con el store interno. Proporciona métodos para obtener el catálogo de mini-apps, buscar, obtener detalles y descargar paquetes.

## Responsabilidades

1. **Obtener catálogo** de mini-apps
2. **Buscar** mini-apps por query
3. **Obtener detalles** de una mini-app
4. **Descargar** paquetes de mini-apps
5. **Gestionar caché** de respuestas

## Arquitectura

```
StoreService
├── StoreAPI (cliente HTTP)
├── CacheManager (caché de respuestas)
└── ErrorManager (manejo de errores)
```

## API

### StoreService

```kotlin
class StoreService(
    private val httpClient: HttpClient,
    private val cacheManager: CacheManager
) {
    private val baseUrl = "https://store.example.com/api/v1"
    
    /**
     * Obtiene el catálogo de mini-apps.
     */
    suspend fun getMiniApps(category: String? = null): List<MiniAppInfo> {
        val cacheKey = "miniapps/${category ?: "all"}"
        
        // Verificar caché
        cacheManager.get(cacheKey)?.let { return it }
        
        // Hacer petición
        val response = httpClient.getJson<List<MiniAppResponse>>(
            url = "$baseUrl/miniapps?category=${category ?: ""}"
        )
        
        // Mapear respuesta
        val miniApps = response.map { it.toMiniAppInfo() }
        
        // Guardar en caché
        cacheManager.put(cacheKey, miniApps)
        
        return miniApps
    }
    
    /**
     * Busca mini-apps por query.
     */
    suspend fun searchMiniApps(query: String): List<MiniAppInfo> {
        if (query.isBlank()) return emptyList()
        
        val response = httpClient.getJson<List<MiniAppResponse>>(
            url = "$baseUrl/search?q=$query"
        )
        
        return response.map { it.toMiniAppInfo() }
    }
    
    /**
     * Obtiene los detalles de una mini-app.
     */
    suspend fun getMiniApp(miniAppId: String): MiniAppInfo {
        val cacheKey = "miniapp/$miniAppId"
        
        // Verificar caché
        cacheManager.get(cacheKey)?.let { return it }
        
        // Hacer petición
        val response = httpClient.getJson<MiniAppResponse>(
            url = "$baseUrl/miniapps/$miniAppId"
        )
        
        val miniApp = response.toMiniAppInfo()
        
        // Guardar en caché
        cacheManager.put(cacheKey, miniApp)
        
        return miniApp
    }
    
    /**
     * Obtiene las categorías disponibles.
     */
    suspend fun getCategories(): List<CategoryInfo> {
        val cacheKey = "categories"
        
        // Verificar caché
        cacheManager.get(cacheKey)?.let { return it }
        
        // Hacer petición
        val response = httpClient.getJson<List<CategoryResponse>>(
            url = "$baseUrl/categories"
        )
        
        val categories = response.map { it.toCategoryInfo() }
        
        // Guardar en caché
        cacheManager.put(cacheKey, categories)
        
        return categories
    }
    
    /**
     * Descarga un paquete de mini-app.
     */
    suspend fun downloadMiniApp(miniAppId: String): ByteArray {
        return httpClient.download(
            url = "$baseUrl/miniapps/$miniAppId/download"
        )
    }
}
```

### Modelos de respuesta

```kotlin
data class MiniAppResponse(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val longDescription: String?,
    val icon: String,
    val screenshots: List<String>,
    val size: Int,
    val hash: String,
    val signature: String,
    val category: String,
    val tags: List<String>,
    val rating: Float,
    val downloads: Int,
    val author: AuthorResponse?,
    val license: String?,
    val minAppVersion: String,
    val targetAppVersion: String,
    val createdAt: String,
    val updatedAt: String
) {
    fun toMiniAppInfo(): MiniAppInfo {
        return MiniAppInfo(
            id = id,
            name = name,
            version = version,
            description = description,
            longDescription = longDescription,
            icon = icon,
            screenshots = screenshots,
            size = size,
            hash = hash,
            signature = signature,
            category = category,
            tags = tags,
            rating = rating,
            downloads = downloads,
            author = author?.toAuthorInfo(),
            license = license,
            minAppVersion = minAppVersion,
            targetAppVersion = targetAppVersion,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}

data class AuthorResponse(
    val name: String,
    val url: String?
) {
    fun toAuthorInfo(): AuthorInfo {
        return AuthorInfo(name = name, url = url)
    }
}

data class CategoryResponse(
    val id: String,
    val name: String,
    val icon: String,
    val count: Int
) {
    fun toCategoryInfo(): CategoryInfo {
        return CategoryInfo(
            id = id,
            name = name,
            icon = icon,
            count = count
        )
    }
}
```

### Modelos de información

```kotlin
data class MiniAppInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val longDescription: String?,
    val icon: String,
    val screenshots: List<String>,
    val size: Int,
    val hash: String,
    val signature: String,
    val category: String,
    val tags: List<String>,
    val rating: Float,
    val downloads: Int,
    val author: AuthorInfo?,
    val license: String?,
    val minAppVersion: String,
    val targetAppVersion: String,
    val createdAt: String,
    val updatedAt: String
)

data class AuthorInfo(
    val name: String,
    val url: String?
)

data class CategoryInfo(
    val id: String,
    val name: String,
    val icon: String,
    val count: Int
)
```

## Caché

### Estrategia

| Datos | TTL | Tamaño máximo |
|-------|-----|---------------|
| Catálogo | 1 hora | 100KB |
| Detalles | 24 horas | 10KB |
| Categorías | 1 hora | 10KB |
| Búsqueda | 5 minutos | 50KB |

### Implementación

```kotlin
class CacheManager(
    private val context: Context
) {
    private val cacheDir = File(context.filesDir, "store/cache")
    
    init {
        cacheDir.mkdirs()
    }
    
    fun <T> get(key: String): T? {
        val file = File(cacheDir, "${key.hashCode()}.json")
        if (!file.exists()) return null
        
        // Verificar TTL
        val ttl = file.metadata().lastModified() + TTL
        if (System.currentTimeMillis() > ttl) {
            file.delete()
            return null
        }
        
        return try {
            val json = file.readText()
            gson.fromJson(json, T::class.java)
        } catch (e: Exception) {
            null
        }
    }
    
    fun <T> put(key: String, value: T) {
        val file = File(cacheDir, "${key.hashCode()}.json")
        val json = gson.toJson(value)
        file.writeText(json)
    }
    
    fun clear() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }
}
```

## Manejo de errores

```kotlin
sealed class StoreException(message: String) : Exception(message) {
    class NetworkError(message: String) : StoreException(message)
    class NotFound(message: String) : StoreException(message)
    class InvalidResponse(message: String) : StoreException(message)
    class ServerError(message: String) : StoreException(message)
}
```

## Seguridad

1. **HTTPS** — todas las peticiones usan HTTPS
2. **Certificate pinning** — verificar certificado del store
3. **Autenticación** — token JWT si es necesario
4. **Rate limiting** — respetar límites del servidor

## Rendimiento

### Objetivos

- **Catálogo:** < 500ms (con caché)
- **Búsqueda:** < 300ms
- **Detalles:** < 200ms (con caché)
- **Descarga:** < 5s para 1MB

### Optimizaciones

1. **Caché agresiva** — catálogo y detalles
2. **Debounce** en búsqueda
3. **Lazy loading** de screenshots
4. **Compresión** — gzip en respuestas

## Próximos pasos

1. Implementar `StoreService`
2. Implementar `CacheManager`
3. Tests unitarios
4. Tests de integración
