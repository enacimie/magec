# Design: MiniAppStorage

## Overview

The MiniAppStorage manages storage for mini-apps. It provides an interface unified for read and write data of mini-apps, both locally and remotely.

## Responsibilities

1. **Store** mini-app data
2. **Read** data of mini-apps
3. **Manage** the storage espacio
4. **Sync** data with the server

## Architecture

```
MiniAppStorage
├── LocalStorage (storage local)
├── RemoteStorage (storage remote)
├── StorageCache (storage cache)
└── StorageManager (storage manager)
```

## storage Flow

```
1. MiniAppStorage.write(key, value)
   └── LocalStorage.write(key, value)
       └── Save in SharedPreferences
       └── Update cache
   
2. MiniAppStorage.read(key)
   └── StorageCache.get(key)
       └── If no is in cache:
           └── LocalStorage.read(key)
           └── Save in cache
       └── Return value
   
3. MiniAppStorage.sync()
   └── RemoteStorage.sync()
       └── Get data remotos
       └── Compare with data locales
       └── Resolver conflicts
       └── Apply changes
```

## Components

### MiniAppStorage

```kotlin
class MiniAppStorage(
    private val context: Context,
    private val local: LocalStorage,
    private val remote: RemoteStorage,
    private val cache: StorageCache,
    private val manager: StorageManager
) {
    /**
     * Writes a value in storage.
     */
    fun write(key: String, value: Any) {
        local.write(key, value)
        cache.put(key, value)
    }
    
    /**
     * Reads a storage value.
     */
    inline fun <reified T> read(key: String, defaultValue: T): T {
        return cache.get(key) as? T ?: local.read(key, defaultValue)
    }
    
    /**
     * Deletes a storage value.
     */
    fun delete(key: String) {
        local.delete(key)
        cache.remove(key)
    }
    
    /**
     * Syncs with the server.
     */
    suspend fun sync(miniAppId: String) {
        manager.sync(miniAppId)
    }
    
    /**
     * Returns the espacio used.
     */
    fun getStorageUsed(): Long {
        return manager.getStorageUsed()
    }
    
    /**
     * Clears storage.
     */
    fun clear() {
        local.clear()
        cache.clear()
    }
}
```

### LocalStorage

```kotlin
class LocalStorage(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_storage", Context.MODE_PRIVATE)
    
    fun write(key: String, value: Any) {
        prefs.edit().apply {
            when (value) {
                is String -> putString(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
                is Boolean -> putBoolean(key, value)
                else -> putString(key, gson.toJson(value))
            }
        }.apply()
    }
    
    inline fun <reified T> read(key: String, defaultValue: T): T {
        return when (T::class) {
            String::class -> prefs.getString(key, defaultValue as? String) as T
            Int::class -> prefs.getInt(key, defaultValue as? Int ?: 0) as T
            Long::class -> prefs.getLong(key, defaultValue as? Long ?: 0L) as T
            Float::class -> prefs.getFloat(key, defaultValue as? Float ?: 0f) as T
            Boolean::class -> prefs.getBoolean(key, defaultValue as? Boolean ?: false) as T
            else -> {
                val json = prefs.getString(key, null)
                if (json != null) {
                    gson.fromJson(json, T::class.java)
                } else {
                    defaultValue
                }
            }
        }
    }
    
    fun delete(key: String) {
        prefs.edit().remove(key).apply()
    }
    
    fun clear() {
        prefs.edit().clear().apply()
    }
}
```

### RemoteStorage

```kotlin
class RemoteStorage(
    private val httpClient: HttpClient
) {
    suspend fun sync(miniAppId: String): SyncData {
        return httpClient.getJson(
            url = "$STORE_URL/miniapps/$miniAppId/sync"
        )
    }
    
    suspend fun upload(miniAppId: String, data: SyncData) {
        httpClient.post(
            url = "$STORE_URL/miniapps/$miniAppId/sync",
            body = data
        )
    }
}
```

### StorageCache

```kotlin
class StorageCache(
    private val maxSize: Int = 100
) {
    private val cache = LruCache<String, Any>(maxSize)
    
    fun get(key: String): Any? = cache.get(key)
    
    fun put(key: String, value: Any) {
        cache.put(key, value)
    }
    
    fun remove(key: String) {
        cache.remove(key)
    }
    
    fun clear() {
        cache.evictAll()
    }
}
```

### StorageManager

```kotlin
class StorageManager(
    private val context: Context
) {
    private val storageDir = File(context.filesDir, "miniapps/storage")
    
    init {
        storageDir.mkdirs()
    }
    
    suspend fun sync(miniAppId: String) {
        // Sync data with the server
    }
    
    fun getStorageUsed(): Long {
        return storageDir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }
    
    fun clear() {
        storageDir.deleteRecursively()
        storageDir.mkdirs()
    }
}
```

## UI integration

```kotlin
@Composable
fun StorageScreen(
    viewModel: StorageViewModel = koinViewModel()
) {
    val storageUsed by viewModel.storageUsed.collectAsState()
    
    Column {
        Text(
            text = "Storage used: ${formatSize(storageUsed)}",
            style = MaterialTheme.typography.bodyMedium
        )
        
        Button(
            onClick = { viewModel.clear() }
        ) {
            Text("Clear storage")
        }
    }
}
```

## Error handling

```kotlin
sealed class StorageException(message: String) : Exception(message) {
    class WriteFailed(message: String) : StorageException(message)
    class ReadFailed(message: String) : StorageException(message)
    class SyncFailed(message: String) : StorageException(message)
    class StorageFull(message: String) : StorageException(message)
}
```

## Performance

### Objetivos

- **Escritura:** < 5ms
- **Lectura:** < 1ms (with cache)
- **Sync:** < 2s

### Optimizations

1. **Cache LRU** - data frecuentes in memory
2. **asynchronous escritura** - do not block the UI
3. **size limit** - maximum 10MB per mini-app

## Security

1. **Encryption** - encrypt sensitive data
2. **Validation** - validate data write before
3. **size limit** - avoid storage excessive
4. **Limpieza** - delete data on the uninstall

## Next steps

1. Implement `MiniAppStorage`
2. Implement `LocalStorage`
3. Implement `RemoteStorage`
4. Implement `StorageCache`
5. Implement `StorageManager`
6. Tests unitarios
