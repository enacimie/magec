# Design: MiniAppUpdate

## Overview

The MiniAppUpdate component manages mini-app updates. It checks whether new versions are available, downloads the updates and installs them.

## Responsibilities

1. **Check** if there is update available
2. **Download** update
3. **Install** update
4. **Manage** the update history

## Architecture

```
MiniAppUpdate
├── UpdateChecker (update checker)
├── UpdateDownloader (update descargador)
├── UpdateInstaller (update instalador)
└── UpdateHistory (update history)
```

## Update flow

```
1. MiniAppUpdate.checkForUpdates(miniAppId)
   └── UpdateChecker.check(miniAppId)
       └── GET /store/miniapps/{id}
       └── Compare versions
       └── Return UpdateInfo
   
2. MiniAppUpdate.downloadUpdate(miniAppId)
   └── UpdateDownloader.download(miniAppId)
       └── GET /store/miniapps/{id}/download
       └── Save in cache
       └── Return package ruta
   
3. MiniAppUpdate.installUpdate(miniAppId)
   └── UpdateInstaller.install(miniAppId)
       └── Check package
       └── Install new version
       └── Update record
       └── Return Boolean
```

## Components

### MiniAppUpdate

```kotlin
class MiniAppUpdate(
    private val checker: UpdateChecker,
    private val downloader: UpdateDownloader,
    private val installer: UpdateInstaller,
    private val history: UpdateHistory
) {
    /**
     * Checks if there is update available.
     */
    suspend fun checkForUpdates(miniAppId: String): UpdateInfo {
        return checker.check(miniAppId)
    }
    
    /**
     * Downloads an update.
     */
    suspend fun downloadUpdate(miniAppId: String): String {
        return downloader.download(miniAppId)
    }
    
    /**
     * Installs an update.
     */
    suspend fun installUpdate(miniAppId: String): Boolean {
        return installer.install(miniAppId)
    }
    
    /**
     * Returns the update history.
     */
    fun getUpdateHistory(miniAppId: String): List<UpdateRecord> {
        return history.get(miniAppId)
    }
    
    /**
     * Checks if a mini-app is actualizada.
     */
    fun isUpToDate(miniAppId: String): Boolean {
        val info = checker.check(miniAppId)
        return !info.hasUpdate
    }
}
```

### UpdateChecker

```kotlin
class UpdateChecker(
    private val httpClient: HttpClient,
    private val registry: MiniAppRegistry
) {
    suspend fun check(miniAppId: String): UpdateInfo {
        val installed = registry.get(miniAppId) ?: return UpdateInfo(
            miniAppId = miniAppId,
            hasUpdate = false
        )
        
        val remote = httpClient.getJson<MiniAppResponse>(
            url = "$STORE_URL/miniapps/$miniAppId"
        )
        
        val hasUpdate = compareVersions(installed.version, remote.version) < 0
        
        return UpdateInfo(
            miniAppId = miniAppId,
            hasUpdate = hasUpdate,
            currentVersion = installed.version,
            latestVersion = remote.version,
            releaseNotes = remote.releaseNotes,
            forceUpdate = remote.forceUpdate
        )
    }
    
    private fun compareVersions(v1: String, v2: String): Int {
        val parts1 = v1.split(".").map { it.toIntOrNull() ?: 0 }
        val parts2 = v2.split(".").map { it.toIntOrNull() ?: 0 }
        
        for (i in 0 until maxOf(parts1.size, parts2.size)) {
            val p1 = parts1.getOrElse(i) { 0 }
            val p2 = parts2.getOrElse(i) { 0 }
            if (p1 != p2) return p1.compareTo(p2)
        }
        
        return 0
    }
}
```

### UpdateDownloader

```kotlin
class UpdateDownloader(
    private val httpClient: HttpClient,
    private val cacheManager: CacheManager
) {
    suspend fun download(miniAppId: String): String {
        val packagePath = cacheManager.get(miniAppId)
        if (packagePath != null) {
            return packagePath
        }
        
        val bytes = httpClient.download(
            url = "$STORE_URL/miniapps/$miniAppId/download"
        )
        
        val path = cacheManager.put(miniAppId, bytes)
        return path
    }
}
```

### UpdateInstaller

```kotlin
class UpdateInstaller(
    private val verifier: MiniAppVerifier,
    private val registry: MiniAppRegistry,
    private val manager: MiniAppManager
) {
    suspend fun install(miniAppId: String): Boolean {
        val packagePath = cacheManager.get(miniAppId) ?: return false
        
        // Check package
        val manifest = getManifest(miniAppId)
        if (!verifier.verify(packagePath, manifest.hash, manifest.signature)) {
            return false
        }
        
        // Install
        manager.install(miniAppId)
        
        return true
    }
}
```

### UpdateHistory

```kotlin
class UpdateHistory(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_updates", Context.MODE_PRIVATE)
    
    fun add(record: UpdateRecord) {
        val records = getAll().toMutableList()
        records.add(0, record)
        save(records)
    }
    
    fun getAll(): List<UpdateRecord> {
        val json = prefs.getString("updates", "[]") ?: "[]"
        return gson.fromJson(json, Array<UpdateRecord>::class.java).toList()
    }
    
    fun get(miniAppId: String): List<UpdateRecord> {
        return getAll().filter { it.miniAppId == miniAppId }
    }
    
    fun clear(miniAppId: String) {
        val records = getAll().filter { it.miniAppId != miniAppId }
        save(records)
    }
    
    private fun save(records: List<UpdateRecord>) {
        val json = gson.toJson(records)
        prefs.edit().putString("updates", json).apply()
    }
}
```

### Modelos data

```kotlin
data class UpdateInfo(
    val miniAppId: String,
    val hasUpdate: Boolean,
    val currentVersion: String? = null,
    val latestVersion: String? = null,
    val releaseNotes: String? = null,
    val forceUpdate: Boolean = false
)

data class UpdateRecord(
    val id: String,
    val miniAppId: String,
    val fromVersion: String,
    val toVersion: String,
    val timestamp: Long = System.currentTimeMillis()
)
```

## UI integration

```kotlin
@Composable
fun UpdateScreen(
    viewModel: UpdateViewModel = koinViewModel()
) {
    val updates by viewModel.updates.collectAsState()
    
    LazyColumn {
        items(updates, key = { it.miniAppId }) { update ->
            UpdateCard(
                update = update,
                onUpdate = { viewModel.update(update.miniAppId) }
            )
        }
    }
}
```

## Error handling

```kotlin
sealed class UpdateException(message: String) : Exception(message) {
    class CheckFailed(message: String) : UpdateException(message)
    class DownloadFailed(message: String) : UpdateException(message)
    class InstallFailed(message: String) : UpdateException(message)
    class VerificationFailed(message: String) : UpdateException(message)
}
```

## Performance

### Objetivos

- **Verification:** < 200ms
- **Downloads:** < 5s for 1MB
- **Installation:** < 500ms

### Optimizations

1. **packages cache** - avoid descargas repetidas
2. **Downloads in background** - do not block the UI
3. **incremental verification** - only check changes

## Security

1. **hash verification** - SHA-256
2. **signature verification** - ECDSA
3. **version validation** - do not install older versions
4. **Rollback** - revertir in error case

## Next steps

1. Implement `MiniAppUpdate`
2. Implement `UpdateChecker`
3. Implement `UpdateDownloader`
4. Implement `UpdateInstaller`
5. Implement `UpdateHistory`
6. Tests unitarios
