# Design: MiniAppBackup

## Overview

The MiniAppBackup component manages mini-app backups. It lets you create backups of installed mini-apps and restore them in case of data loss or corruption.

## Responsibilities

1. **Create** backups of mini-apps
2. **Restore** mini-apps from backups
3. **Manage** the backups history
4. **Check** backups integridad

## Architecture

```
MiniAppBackup
├── BackupCreator (backups creador)
├── BackupRestorer (backups restaurador)
├── BackupManager (backup manager)
└── IntegrityVerifier (checker integrity)
```

## Flow backup

```
1. MiniAppBackup.createBackup(miniAppId)
   └── BackupCreator.create(miniAppId)
       └── Comprimir /data/miniapps/{miniAppId}/
       └── Compute hash
       └── Save in /data/miniapps/backups/{miniAppId}/{timestamp}.zip
       └── Return backup ruta
   
2. MiniAppBackup.restoreBackup(miniAppId, backupPath)
   └── BackupRestorer.restore(miniAppId, backupPath)
       └── Check integridad
       └── Descomprimir backup
       └── Reemplazar /data/miniapps/{miniAppId}/
       └── Return Boolean
```

## Components

### MiniAppBackup

```kotlin
class MiniAppBackup(
    private val context: Context,
    private val creator: BackupCreator,
    private val restorer: BackupRestorer,
    private val manager: BackupManager,
    private val verifier: IntegrityVerifier
) {
    /**
     * Creates a backup of the mini-app.
     */
    suspend fun createBackup(miniAppId: String): String {
        return creator.create(miniAppId)
    }
    
    /**
     * Restores a mini-app from a backup.
     */
    suspend fun restoreBackup(miniAppId: String, backupPath: String): Boolean {
        return restorer.restore(miniAppId, backupPath)
    }
    
    /**
     * Returns backups of the mini-app.
     */
    fun getBackups(miniAppId: String): List<BackupInfo> {
        return manager.getBackups(miniAppId)
    }
    
    /**
     * Deletes a backup.
     */
    fun deleteBackup(backupId: String) {
        manager.delete(backupId)
    }
    
    /**
     * Checks a backup integridad.
     */
    fun verifyBackup(backupPath: String): Boolean {
        return verifier.verify(backupPath)
    }
}
```

### BackupCreator

```kotlin
class BackupCreator(
    private val context: Context
) {
    suspend fun create(miniAppId: String): String {
        val sourceDir = File(context.filesDir, "miniapps/installed/$miniAppId")
        if (!sourceDir.exists()) {
            throw BackupException("Mini-app not found: $miniAppId")
        }
        
        val backupDir = File(context.filesDir, "miniapps/backups/$miniAppId")
        backupDir.mkdirs()
        
        val timestamp = System.currentTimeMillis()
        val backupPath = File(backupDir, "$timestamp.zip")
        
        // Comprimir directorio
        ZipOutputStream(backupPath.outputStream()).use { zip ->
            sourceDir.walkTopDown().forEach { file ->
                val relativePath = file.relativeTo(sourceDir).path
                if (file.isDirectory) {
                    zip.putNextEntry(ZipEntry("$relativePath/"))
                    zip.closeEntry()
                } else {
                    zip.putNextEntry(ZipEntry(relativePath))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        
        // Compute hash
        val hash = calculateHash(backupPath)
        
        // Save metadata
        saveMetadata(backupPath, hash)
        
        return backupPath.absolutePath
    }
    
    private fun calculateHash(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read > 0) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    
    private fun saveMetadata(backupPath: File, hash: String) {
        val metadataPath = File(backupPath.parentFile, "${backupPath.name}.json")
        val metadata = BackupMetadata(
            path = backupPath.absolutePath,
            hash = hash,
            createdAt = System.currentTimeMillis()
        )
        metadataPath.writeText(gson.toJson(metadata))
    }
}
```

### BackupRestorer

```kotlin
class BackupRestorer(
    private val context: Context
) {
    suspend fun restore(miniAppId: String, backupPath: String): Boolean {
        val backupFile = File(backupPath)
        if (!backupFile.exists()) {
            throw BackupException("Backup not found: $backupPath")
        }
        
        // Check integridad
        if (!verifyIntegrity(backupFile)) {
            throw BackupException("Backup integrity check failed")
        }
        
        val targetDir = File(context.filesDir, "miniapps/installed/$miniAppId")
        
        // Delete version current
        if (targetDir.exists()) {
            targetDir.deleteRecursively()
        }
        
        // Descomprimir backup
        targetDir.mkdirs()
        ZipFile(backupFile).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val file = File(targetDir, entry.name)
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
        
        return true
    }
    
    private fun verifyIntegrity(backupFile: File): Boolean {
        val metadataPath = File(backupFile.parentFile, "${backupFile.name}.json")
        if (!metadataPath.exists()) return false
        
        val metadata = gson.fromJson(metadataPath.readText(), BackupMetadata::class.java)
        val currentHash = calculateHash(backupFile)
        
        return currentHash == metadata.hash
    }
    
    private fun calculateHash(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read > 0) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
```

### BackupManager

```kotlin
class BackupManager(
    private val context: Context
) {
    private val backupDir = File(context.filesDir, "miniapps/backups")
    
    init {
        backupDir.mkdirs()
    }
    
    fun getBackups(miniAppId: String): List<BackupInfo> {
        val miniAppBackupDir = File(backupDir, miniAppId)
        if (!miniAppBackupDir.exists()) return emptyList()
        
        return miniAppBackupDir.listFiles()
            ?.filter { it.extension == "zip" }
            ?.map { file ->
                val metadataPath = File(file.parentFile, "${file.name}.json")
                val metadata = if (metadataPath.exists()) {
                    gson.fromJson(metadataPath.readText(), BackupMetadata::class.java)
                } else {
                    null
                }
                
                BackupInfo(
                    id = file.nameWithoutExtension,
                    miniAppId = miniAppId,
                    path = file.absolutePath,
                    size = file.length(),
                    createdAt = metadata?.createdAt ?: file.lastModified(),
                    hash = metadata?.hash ?: ""
                )
            }
            ?.sortedByDescending { it.createdAt }
            ?: emptyList()
    }
    
    fun delete(backupId: String) {
        backupDir.walkTopDown()
            .filter { it.name.startsWith("$backupId.") }
            .forEach { it.delete() }
    }
    
    fun clear(miniAppId: String) {
        File(backupDir, miniAppId).deleteRecursively()
    }
}
```

### Modelos data

```kotlin
data class BackupInfo(
    val id: String,
    val miniAppId: String,
    val path: String,
    val size: Long,
    val createdAt: Long,
    val hash: String
)

data class BackupMetadata(
    val path: String,
    val hash: String,
    val createdAt: Long
)
```

## UI integration

```kotlin
@Composable
fun BackupScreen(
    viewModel: BackupViewModel = koinViewModel()
) {
    val backups by viewModel.backups.collectAsState()
    
    LazyColumn {
        items(backups, key = { it.id }) { backup ->
            BackupCard(
                backup = backup,
                onRestore = { viewModel.restore(backup) },
                onDelete = { viewModel.delete(backup.id) }
            )
        }
    }
}
```

## Error handling

```kotlin
sealed class BackupException(message: String) : Exception(message) {
    class BackupNotFound(message: String) : BackupException(message)
    class RestoreFailed(message: String) : BackupException(message)
    class IntegrityCheckFailed(message: String) : BackupException(message)
    class StorageFull(message: String) : BackupException(message)
}
```

## Performance

### Objetivos

- **Backup creation:** < 1s per 1MB
- **Restoration:** < 1s for 1MB
- **Integrity verification:** < 100ms

### Optimizations

1. **Compression** - ZIP with deflate
2. **backups cache** - maintain last 5 backups
3. **automatic cleanup** - delete old backups

## Security

1. **Verification integrity** - hash SHA-256
2. **size limit** - backups < 10MB
3. **backups limit** - maximum 5 per mini-app
4. **Encryption optional** - encrypt backups sensitive

## Next steps

1. Implement `MiniAppBackup`
2. Implement `BackupCreator`
3. Implement `BackupRestorer`
4. Implement `BackupManager`
5. Implement `IntegrityVerifier`
6. Tests unitarios
