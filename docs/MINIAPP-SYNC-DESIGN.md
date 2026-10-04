# Diseño: MiniAppSync

## Visión general

El MiniAppSync es el componente que gestiona la sincronización de las mini-apps. Permite sincronizar datos entre la app y el servidor, y entre diferentes dispositivos.

## Responsabilidades

1. **Sincronizar** datos de mini-apps
2. **Gestionar** conflictos de sincronización
3. **Mantener** estado de sincronización
4. **Notificar** cambios de sincronización

## Arquitectura

```
MiniAppSync
├── SyncEngine (motor de sincronización)
├── ConflictResolver (resolutor de conflictos)
├── SyncState (estado de sincronización)
└── SyncNotifier (notificador de sincronización)
```

## Flujo de sincronización

```
1. MiniAppSync.sync(miniAppId)
   └── SyncEngine.sync(miniAppId)
       └── Obtener datos locales
       └── Obtener datos remotos
       └── Comparar versiones
       └── Resolver conflictos
       └── Aplicar cambios
       └── Actualizar estado
   
2. MiniAppSync.resolveConflict(conflict)
   └── ConflictResolver.resolve(conflict)
       └── Aplicar estrategia de resolución
       └── Retornar resolución
```

## Componentes

### MiniAppSync

```kotlin
class MiniAppSync(
    private val engine: SyncEngine,
    private val resolver: ConflictResolver,
    private val state: SyncState,
    private val notifier: SyncNotifier
) {
    /**
     * Sincroniza una mini-app.
     */
    suspend fun sync(miniAppId: String): SyncResult {
        return engine.sync(miniAppId)
    }
    
    /**
     * Resuelve un conflicto.
     */
    fun resolveConflict(conflict: SyncConflict): ConflictResolution {
        return resolver.resolve(conflict)
    }
    
    /**
     * Obtiene el estado de sincronización.
     */
    fun getSyncState(miniAppId: String): SyncStateValue {
        return state.get(miniAppId)
    }
    
    /**
     * Verifica si una mini-app está sincronizada.
     */
    fun isSynced(miniAppId: String): Boolean {
        return state.get(miniAppId) == SyncStateValue.SYNCED
    }
    
    /**
     * Fuerza la sincronización.
     */
    suspend fun forceSync(miniAppId: String): SyncResult {
        return engine.forceSync(miniAppId)
    }
}
```

### SyncEngine

```kotlin
class SyncEngine(
    private val httpClient: HttpClient,
    private val localStorage: LocalStorage
) {
    suspend fun sync(miniAppId: String): SyncResult {
        val localData = localStorage.get(miniAppId)
        val remoteData = httpClient.getJson<SyncData>(
            url = "$STORE_URL/miniapps/$miniAppId/sync"
        )
        
        val conflicts = findConflicts(localData, remoteData)
        
        if (conflicts.isEmpty()) {
            // Sin conflictos, aplicar cambios remotos
            localStorage.put(miniAppId, remoteData)
            return SyncResult.Success
        }
        
        // Resolver conflictos
        val resolved = conflicts.map { resolveConflict(it) }
        val merged = mergeData(localData, remoteData, resolved)
        
        localStorage.put(miniAppId, merged)
        
        return SyncResult.SuccessWithConflicts(resolved.size)
    }
    
    suspend fun forceSync(miniAppId: String): SyncResult {
        val remoteData = httpClient.getJson<SyncData>(
            url = "$STORE_URL/miniapps/$miniAppId/sync"
        )
        
        localStorage.put(miniAppId, remoteData)
        
        return SyncResult.Success
    }
    
    private fun findConflicts(local: SyncData, remote: SyncData): List<SyncConflict> {
        // Encontrar conflictos entre datos locales y remotos
        return emptyList()
    }
    
    private fun resolveConflict(conflict: SyncConflict): ConflictResolution {
        // Resolver conflicto individual
        return ConflictResolution.UseRemote
    }
    
    private fun mergeData(local: SyncData, remote: SyncData, resolutions: List<ConflictResolution>): SyncData {
        // Fusionar datos con resoluciones
        return remote
    }
}
```

### ConflictResolver

```kotlin
class ConflictResolver {
    
    fun resolve(conflict: SyncConflict): ConflictResolution {
        return when (conflict.strategy) {
            ConflictStrategy.LOCAL_WINS -> ConflictResolution.UseLocal
            ConflictStrategy.REMOTE_WINS -> ConflictResolution.UseRemote
            ConflictStrategy.MERGE -> merge(conflict)
            ConflictStrategy.MANUAL -> ConflictResolution.AskUser
        }
    }
    
    private fun merge(conflict: SyncConflict): ConflictResolution {
        // Fusionar datos
        return ConflictResolution.UseMerged
    }
}

enum class ConflictStrategy {
    LOCAL_WINS,
    REMOTE_WINS,
    MERGE,
    MANUAL
}

enum class ConflictResolution {
    UseLocal,
    UseRemote,
    UseMerged,
    AskUser
}
```

### SyncState

```kotlin
class SyncState(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_sync_state", Context.MODE_PRIVATE)
    
    fun get(miniAppId: String): SyncStateValue {
        val value = prefs.getString("state_$miniAppId", SyncStateValue.SYNCED.name)
        return SyncStateValue.valueOf(value ?: SyncStateValue.SYNCED.name)
    }
    
    fun set(miniAppId: String, state: SyncStateValue) {
        prefs.edit().putString("state_$miniAppId", state.name).apply()
    }
    
    fun getLastSync(miniAppId: String): Long {
        return prefs.getLong("last_sync_$miniAppId", 0)
    }
    
    fun setLastSync(miniAppId: String, timestamp: Long) {
        prefs.edit().putLong("last_sync_$miniAppId", timestamp).apply()
    }
}

enum class SyncStateValue {
    SYNCED,
    SYNCING,
    ERROR,
    OFFLINE
}
```

### SyncNotifier

```kotlin
class SyncNotifier {
    
    fun notifySyncStarted(miniAppId: String) {
        // Notificar inicio de sincronización
    }
    
    fun notifySyncCompleted(miniAppId: String) {
        // Notificar fin de sincronización
    }
    
    fun notifySyncError(miniAppId: String, error: String) {
        // Notificar error de sincronización
    }
    
    fun notifyConflict(miniAppId: String, conflict: SyncConflict) {
        // Notificar conflicto
    }
}
```

### Modelos de datos

```kotlin
data class SyncData(
    val miniAppId: String,
    val version: String,
    val data: Map<String, Any>,
    val timestamp: Long
)

data class SyncConflict(
    val id: String,
    val miniAppId: String,
    val field: String,
    val localValue: Any?,
    val remoteValue: Any?,
    val strategy: ConflictStrategy
)

sealed class SyncResult {
    object Success : SyncResult()
    data class SuccessWithConflicts(val count: Int) : SyncResult()
    data class Error(val message: String) : SyncResult()
}
```

## Integración con UI

```kotlin
@Composable
fun SyncScreen(
    viewModel: SyncViewModel = koinViewModel()
) {
    val syncStates by viewModel.syncStates.collectAsState()
    
    LazyColumn {
        items(syncStates.entries.toList(), key = { it.key }) { (miniAppId, state) ->
            SyncCard(
                miniAppId = miniAppId,
                state = state,
                onSync = { viewModel.sync(miniAppId) }
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class SyncException(message: String) : Exception(message) {
    class SyncFailed(message: String) : SyncException(message)
    class ConflictResolutionFailed(message: String) : SyncException(message)
    class NetworkError(message: String) : SyncException(message)
    class StorageError(message: String) : SyncException(message)
}
```

## Rendimiento

### Objetivos

- **Sincronización:** < 2s para 1MB
- **Resolución de conflictos:** < 100ms
- **Notificación:** < 10ms

### Optimizaciones

1. **Sincronización incremental** — solo sincronizar cambios
2. **Caché de datos** — evitar descargas repetidas
3. **Sincronización en segundo plano** — no bloquear UI

## Seguridad

1. **Autenticación** — verificar identidad del usuario
2. **Autorización** — verificar permisos de sincronización
3. **Cifrado** — cifrar datos en tránsito
4. **Integridad** — verificar hash de datos

## Próximos pasos

1. Implementar `MiniAppSync`
2. Implementar `SyncEngine`
3. Implementar `ConflictResolver`
4. Implementar `SyncState`
5. Implementar `SyncNotifier`
6. Tests unitarios
