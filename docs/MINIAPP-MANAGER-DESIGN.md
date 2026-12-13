# Design: MiniAppManager

## Overview

The MiniAppManager component is responsible for downloading, verifying and installing mini-apps from the internal store. It manages the full mini-app life cycle: download, verification, installation, update and uninstallation.

## Responsibilities

1. **Download** packages of mini-apps from store
2. **Check** integridad (hash) and autenticidad (firma)
3. **Install** mini-apps in the directorio local
4. **Update** mini-apps installed
5. **Uninstall** mini-apps
6. **Manage** the packages cache

## Architecture

```
MiniAppManager
├── DownloadManager (downloads HTTP)
├── VerificationManager (verification hash/firma)
├── InstallationManager (install/uninstall)
├── UpdateManager (update)
└── CacheManager (packages cache)
```

## Installation flow

```
1. MiniAppManager.install(miniAppId)
   └── DownloadManager.download(miniAppId)
       └── GET /store/miniapps/{id}/download
       └── Save in /data/miniapps/cache/{id}.zip
   
2. VerificationManager.verify(packagePath, expectedHash, signature)
   └── Compute hash SHA-package 256
   └── Compare with expectedHash
   └── Verify the ECDSA signature with the public key
   └── Return Boolean
   
3. InstallationManager.install(packagePath, miniAppId)
   └── Descomprimir ZIP in /data/miniapps/installed/{id}/
   └── Read manifest.json
   └── Validate structure
   └── Record in MiniAppRegistry
   
4. CacheManager.cleanup(miniAppId)
   └── Delete cache package
```

## Components

### MiniAppManager

```kotlin
class MiniAppManager(
    private val context: Context,
    private val httpClient: HttpClient,
    private val verifier: MiniAppVerifier,
    private val registry: MiniAppRegistry,
    private val cacheManager: CacheManager
) {
    /**
     * Installs a mini-app from store.
     */
    suspend fun install(miniAppId: String): MiniApp {
        // 1. Download package
        val packagePath = download(miniAppId)
        
        // 2. Check integridad
        val manifest = getManifest(miniAppId)
        if (!verifier.verify(packagePath, manifest.hash, manifest.signature)) {
            throw MiniAppException("Verification failed for $miniAppId")
        }
        
        // 3. Install
        installPackage(packagePath, miniAppId)
        
        // 4. Record
        val miniApp = MiniApp(
            id = manifest.id,
            name = manifest.name,
            version = manifest.version,
            description = manifest.description,
            icon = manifest.icon,
            isEnabled = true
        )
        registry.register(miniApp)
        
        // 5. Clear cache
        cacheManager.remove(miniAppId)
        
        return miniApp
    }
    
    /**
     * Updates a mini-app installed.
     */
    suspend fun update(miniAppId: String): MiniApp {
        // Uninstall version current
        uninstall(miniAppId)
        // Install new version
        return install(miniAppId)
    }
    
    /**
     * Uninstall a mini-app.
     */
    suspend fun uninstall(miniAppId: String) {
        // Delete directorio
        val dir = File(context.filesDir, "miniapps/installed/$miniAppId")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        
        // Unregister
        registry.unregister(miniAppId)
    }
    
    /**
     * Checks if a mini-app is installed.
     */
    fun isInstalled(miniAppId: String): Boolean {
        val dir = File(context.filesDir, "miniapps/installed/$miniAppId")
        return dir.exists() && File(dir, "manifest.json").exists()
    }
    
    /**
     * Returns the mini-apps installed.
     */
    fun getInstalled(): List<MiniApp> {
        return registry.getAll()
    }
    
    /**
     * Downloads a package from store.
     */
    private suspend fun download(miniAppId: String): String {
        val cacheDir = File(context.filesDir, "miniapps/cache")
        cacheDir.mkdirs()
        
        val packagePath = File(cacheDir, "$miniAppId.zip")
        
        httpClient.download(
            url = "$STORE_URL/miniapps/$miniAppId/download",
            destination = packagePath
        )
        
        return packagePath.absolutePath
    }
    
    /**
     * Returns the manifest of the mini-app.
     */
    private suspend fun getManifest(miniAppId: String): MiniAppManifest {
        return httpClient.getJson(
            url = "$STORE_URL/miniapps/$miniAppId",
            type = MiniAppManifest::class.java
        )
    }
    
    /**
     * Installs a package in the directorio local.
     */
    private fun installPackage(packagePath: String, miniAppId: String) {
        val installDir = File(context.filesDir, "miniapps/installed/$miniAppId")
        installDir.mkdirs()
        
        // Descomprimir ZIP
        ZipFile(packagePath).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val file = File(installDir, entry.name)
                if (entry.isDirectory) {
                    file.mkdirs()
                } else {
                    file.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        file.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
    }
}
```

### MiniAppVerifier

```kotlin
class MiniAppVerifier {
    
    /**
     * Checks the integridad and a package autenticidad.
     */
    fun verify(packagePath: String, expectedHash: String, signature: String): Boolean {
        // 1. Check hash SHA-256
        val actualHash = calculateHash(packagePath)
        if (actualHash != expectedHash) {
            return false
        }
        
        // 2. Check firma ECDSA
        return verifySignature(packagePath, signature, PUBLIC_KEY)
    }
    
    /**
     * Computes the hash SHA-a file 256.
     */
    private fun calculateHash(filePath: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        File(filePath).inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read > 0) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    
    /**
     * Checks the firma a file ECDSA.
     */
    private fun verifySignature(filePath: String, signature: String, publicKey: String): Boolean {
        // ECDSA verification implementation
        // ...
        return true
    }
    
    companion object {
        private const val PUBLIC_KEY = "-----BEGIN PUBLIC KEY-----\n..."
    }
}
```

### CacheManager

```kotlin
class CacheManager(
    private val context: Context,
    private val maxCacheSize: Long = 100 * 1024 * 1024 // 100MB
) {
    private val cacheDir = File(context.filesDir, "miniapps/cache")
    
    init {
        cacheDir.mkdirs()
    }
    
    /**
     * Adds a package on the cache.
     */
    fun put(miniAppId: String, packagePath: String) {
        val dest = File(cacheDir, "$miniAppId.zip")
        File(packagePath).copyTo(dest, overwrite = true)
        cleanup()
    }
    
    /**
     * Returns a cache package.
     */
    fun get(miniAppId: String): String? {
        val file = File(cacheDir, "$miniAppId.zip")
        return if (file.exists()) file.absolutePath else null
    }
    
    /**
     * Deletes a cache package.
     */
    fun remove(miniAppId: String) {
        File(cacheDir, "$miniAppId.zip").delete()
    }
    
    /**
     * Clears the cache if excede the size maximum.
     */
    private fun cleanup() {
        val files = cacheDir.listFiles() ?: return
        val totalSize = files.sumOf { it.length() }
        
        if (totalSize > maxCacheSize) {
            // Delete files more old
            files.sortedBy { it.lastModified() }
                .takeWhile { totalSize - it.length() > maxCacheSize }
                .forEach { it.delete() }
        }
    }
}
```

## directorios Structure

```
/data/miniapps/
├── cache/ # Packages descargados
│   └── {miniapp-id}.zip
├── installed/                # Mini-apps installed
│   └── {miniapp-id}/
│       ├── manifest.json
│       ├── screens/
│       │   ├── home.yaml
│       │   ├── detail.yaml
│       │   └── form.yaml
│       ├── entities.yaml
│       ├── theme.yaml
│       └── assets/
│           ├── icon.png
│           └── logo.png
└── registry.json # Record of mini-apps installed
```

## Error handling

```kotlin
sealed class MiniAppException(message: String) : Exception(message) {
    class DownloadFailed(message: String) : MiniAppException(message)
    class VerificationFailed(message: String) : MiniAppException(message)
    class InstallationFailed(message: String) : MiniAppException(message)
    class MiniAppNotFound(message: String) : MiniAppException(message)
    class InvalidManifest(message: String) : MiniAppException(message)
}
```

## Security

1. **hash verification** - SHA-package 256
2. **signature verification** - ECDSA with the public key of the store
3. **Validation structure** - manifest.json valid
4. **size limit** - packages < 10MB
5. **Sandbox** - mini-apps cannot access native code

## Performance

### Objetivos

- **Downloads:** < 5s for 1MB
- **Verification:** < 100ms
- **Installation:** < 500ms

### Optimizations

1. **packages cache** - avoid descargas repetidas
2. **Downloads in background** - do not block the UI
3. **Compression** - packages ZIP comprimidos
4. **Incremental** - only download changes

## Next steps

1. Implement `MiniAppManager`
2. Implement `MiniAppVerifier`
3. Implement `CacheManager`
4. Tests unitarios
5. Integration tests
