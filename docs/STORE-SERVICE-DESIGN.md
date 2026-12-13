# Design: StoreService

## Overview

StoreService is the component that talks to the internal store. It provides methods to get the mini-app catalog, search, fetch details and download packages.

## Responsibilities

1. **Get the catalog** of mini-apps
2. **Search** mini-apps by query
3. **Get details** of a mini-app
4. **Download** mini-app packages
5. **Manage the response cache**

## Architecture

```
StoreService
├── StoreAPI (cliente HTTP)
├── CacheManager (response cache)
└── ErrorManager (error handling)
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
     * Gets the mini-app catalog.
     */
    suspend fun getMiniApps(category: String? = null): List<MiniAppInfo> {
        val cacheKey = "miniapps/${category ?: "all"}"
        
        // Check the cache
        cacheManager.get(cacheKey)?.let { return it }
        
        // Make the request
        val response = httpClient.getJson<List<MiniAppResponse>>(
            url = "$baseUrl/miniapps?category=${category ?: ""}"
        )
        
        // Mapear respuesta
        val miniApps = response.map { it.toMiniAppInfo() }
        
        // Save to cache
        cacheManager.put(cacheKey, miniApps)
        
        return miniApps
    }
    
    /**
     * Searches mini-apps by query.
     */
    suspend fun searchMiniApps(query: String): List<MiniAppInfo> {
        if (query.isBlank()) return emptyList()
        
        val response = httpClient.getJson<List<MiniAppResponse>>(
            url = "$baseUrl/search?q=$query"
        )
        
        return response.map { it.toMiniAppInfo() }
    }
    
    /**
     * Gets the details of a mini-app.
     */
    suspend fun getMiniApp(miniAppId: String): MiniAppInfo {
        val cacheKey = "miniapp/$miniAppId"
        
        // Check the cache
        cacheManager.get(cacheKey)?.let { return it }
        
        // Make the request
        val response = httpClient.getJson<MiniAppResponse>(
            url = "$baseUrl/miniapps/$miniAppId"
        )
        
        val miniApp = response.toMiniAppInfo()
        
        // Save to cache
        cacheManager.put(cacheKey, miniApp)
        
        return miniApp
    }
    
    /**
     * Gets the available categories.
     */
    suspend fun getCategories(): List<CategoryInfo> {
        val cacheKey = "categories"
        
        // Check the cache
        cacheManager.get(cacheKey)?.let { return it }
        
        // Make the request
        val response = httpClient.getJson<List<CategoryResponse>>(
            url = "$baseUrl/categories"
        )
        
        val categories = response.map { it.toCategoryInfo() }
        
        // Save to cache
        cacheManager.put(cacheKey, categories)
        
        return categories
    }
    
    /**
     * Downloads a mini-app package.
     */
    suspend fun downloadMiniApp(miniAppId: String): ByteArray {
        return httpClient.download(
            url = "$baseUrl/miniapps/$miniAppId/download"
        )
    }
}
```

### Response models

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

### Information models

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

## Cache

### Strategy

| Data | TTL | Max size |
|-------|-----|---------------|
| Catalog | 1 hour | 100KB |
| Details | 24 hours | 10KB |
| Categories | 1 hour | 10KB |
| Search | 5 minutes | 50KB |

### Implementation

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
        
        // Check TTL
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

## Error handling

```kotlin
sealed class StoreException(message: String) : Exception(message) {
    class NetworkError(message: String) : StoreException(message)
    class NotFound(message: String) : StoreException(message)
    class InvalidResponse(message: String) : StoreException(message)
    class ServerError(message: String) : StoreException(message)
}
```

## Security

1. **HTTPS** - all requests use HTTPS
2. **Certificate pinning** - verify the store certificate
3. **Authentication** - JWT token when needed
4. **Rate limiting** - respect server limits

## Performance

### Objectives

- **Catalog:** < 500ms (with cache)
- **Search:** < 300ms
- **Details:** < 200ms (with cache)
- **Download:** < 5s for 1MB

### Optimizations

1. **Aggressive caching** - catalog and details
2. **Debounce** on search
3. **Lazy loading** of screenshots
4. **Compression** - gzip on responses

## Next steps

1. Implement `StoreService`
2. Implement `CacheManager`
3. Unit tests
4. Integration tests
