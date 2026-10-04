# Diseño: MiniAppStorage

## Visión general

El MiniAppStorage es el componente que gestiona el almacenamiento de las mini-apps. Proporciona una interfaz unificada para leer y escribir datos de mini-apps, tanto en local como en remoto.

## Responsabilidades

1. **Almacenar** datos de mini-apps
2. **Leer** datos de mini-apps
3. **Gestionar** el espacio de almacenamiento
4. **Sincronizar** datos con el servidor

## Arquitectura

```
MiniAppStorage
├── LocalStorage (almacenamiento local)
├── RemoteStorage (almacenamiento remoto)
├── StorageCache (caché de almacenamiento)
└── StorageManager (gestor de almacenamiento)
```

## Flujo de almacenamiento

```
1. MiniAppStorage.write(key, value)
   └── LocalStorage.write(key, value)
       └── Guardar en SharedPreferences
       └── Actualizar caché
   
2. MiniAppStorage.read(key)
   └── StorageCache.get(key)
       └── Si no está en caché:
           └── LocalStorage.read(key)
           └── Guardar en caché
       └── Retornar valor
   
3. MiniAppStorage.sync()
   └── RemoteStorage.sync()
       └── Obtener datos remotos
       └── Comparar con datos locales
       └── Resolver conflictos
       └── Aplicar cambios
```

## Componentes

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
     * Escribe un valor en el almacenamiento.
     */
    fun write(key: String, value: Any) {
        local.write(key, value)
        cache.put(key, value)
    }
    
    /**
     * Lee un valor del almacenamiento.
     */
    inline fun <reified T> read(key: String, defaultValue: T): T {
        return cache.get(key) as? T ?: local.read(key, defaultValue)
    }
    
    /**
     * Elimina un valor del almacenamiento.
     */
    fun delete(key: String) {
        local.delete(key)
        cache.remove(key)
    }
    
    /**
     * Sincroniza con el servidor.
     */
    suspend fun sync(miniAppId: String) {
        manager.sync(miniAppId)
    }
    
    /**
     * Obtiene el espacio usado.
     */
    fun getStorageUsed(): Long {
        return manager.getStorageUsed()
    }
    
    /**
     * Limpia el almacenamiento.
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
        // Sincronizar datos con el servidor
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

## Integración con UI

```kotlin
@Composable
fun StorageScreen(
    viewModel: StorageViewModel = koinViewModel()
) {
    val storageUsed by viewModel.storageUsed.collectAsState()
    
    Column {
        Text(
            text = "Almacenamiento usado: ${formatSize(storageUsed)}",
            style = MaterialTheme.typography.bodyMedium
        )
        
        Button(
            onClick = { viewModel.clear() }
        ) {
            Text("Limpiar almacenamiento")
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class StorageException(message: String) : Exception(message) {
    class WriteFailed(message: String) : StorageException(message)
    class ReadFailed(message: String) : StorageException(message)
    class SyncFailed(message: String) : StorageException(message)
    class StorageFull(message: String) : StorageException(message)
}
```

## Rendimiento

### Objetivos

- **Escritura:** < 5ms
- **Lectura:** < 1ms (con caché)
- **Sincronización:** < 2s

### Optimizaciones

1. **Caché LRU** — datos frecuentes en memoria
2. **Escritura asíncrona** — no bloquear UI
3. **Límite de tamaño** — máximo 10MB por mini-app

## Seguridad

1. **Cifrado** — cifrar datos sensibles
2. **Validación** — validar datos antes de escribir
3. **Límite de tamaño** — evitar almacenamiento excesivo
4. **Limpieza** — eliminar datos al desinstalar

## Próximos pasos

1. Implementar `MiniAppStorage`
2. Implementar `LocalStorage`
3. Implementar `RemoteStorage`
4. Implementar `StorageCache`
5. Implementar `StorageManager`
6. Tests unitarios
