# Design: MiniAppSync

## Overview

The MiniAppSync component manages mini-app synchronization. It lets data sync between the app and the server, and between different devices.

## Responsibilities

1. **Sync** mini-app data
2. **Manage** sync conflicts
3. **Maintain** sync state
4. **Notify** sync changes

## Architecture

```
MiniAppSync
├── SyncEngine (sync motor)
├── ConflictResolver (conflicts resolutor)
├── SyncState (sync state)
└── SyncNotifier (sync notifier)
```

## Sync flow

```
1. MiniAppSync.sync(miniAppId)
   └── SyncEngine.sync(miniAppId)
       └── Get data locales
       └── Get data remotos
       └── Compare versions
       └── Resolver conflicts
       └── Apply changes
       └── Update state
   
2. MiniAppSync.resolveConflict(conflict)
   └── ConflictResolver.resolve(conflict)
       └── Apply resolution strategy
       └── Return resolution
```

## Components

### MiniAppSync

```kotlin
class MiniAppSync(
    private val engine: SyncEngine,
    private val resolver: ConflictResolver,
    private val state: SyncState,
    private val notifier: SyncNotifier
) {
    /**
     * Syncs a mini-app.
     */
    suspend fun sync(miniAppId: String): SyncResult {
        return engine.sync(miniAppId)
    }
    
    /**
     * Resuelve a conflict.
     */
    fun resolveConflict(conflict: SyncConflict): ConflictResolution {
        return resolver.resolve(conflict)
    }
    
    /**
     * Returns the sync state.
     */
    fun getSyncState(miniAppId: String): SyncStateValue {
        return state.get(miniAppId)
    }
    
    /**
     * Checks if a mini-app is synced.
     */
    fun isSynced(miniAppId: String): Boolean {
        return state.get(miniAppId) == SyncStateValue.SYNCED
    }
    
    /**
     * Fuerza sync.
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
            // Without conflicts, apply changes remotos
            localStorage.put(miniAppId, remoteData)
            return SyncResult.Success
        }
        
        // Resolver conflicts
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
        // Encontrar conflicts between data locales and remotos
        return emptyList()
    }
    
    private fun resolveConflict(conflict: SyncConflict): ConflictResolution {
        // Resolver conflict individual
        return ConflictResolution.UseRemote
    }
    
    private fun mergeData(local: SyncData, remote: SyncData, resolutions: List<ConflictResolution>): SyncData {
        // Merge data with resoluciones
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
        // Merge data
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
        // Notify sync inicio
    }
    
    fun notifySyncCompleted(miniAppId: String) {
        // Notify sync fin
    }
    
    fun notifySyncError(miniAppId: String, error: String) {
        // Notify sync error
    }
    
    fun notifyConflict(miniAppId: String, conflict: SyncConflict) {
        // Notify conflict
    }
}
```

### Modelos data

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

## UI integration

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

## Error handling

```kotlin
sealed class SyncException(message: String) : Exception(message) {
    class SyncFailed(message: String) : SyncException(message)
    class ConflictResolutionFailed(message: String) : SyncException(message)
    class NetworkError(message: String) : SyncException(message)
    class StorageError(message: String) : SyncException(message)
}
```

## Performance

### Objetivos

- **Sync:** < 2s for 1MB
- **Conflict resolution:** < 100ms
- **Notification:** < 10ms

### Optimizations

1. **incremental sync** - only sync changes
2. **Cache data** - avoid descargas repetidas
3. **Sync in background** - do not block the UI

## Security

1. **Authentication** - check user identity
2. **Authorization** - check sync permissions
3. **Encryption** - encrypt data in transit
4. **Integridad** - check hash data

## Next steps

1. Implement `MiniAppSync`
2. Implement `SyncEngine`
3. Implement `ConflictResolver`
4. Implement `SyncState`
5. Implement `SyncNotifier`
6. Tests unitarios
