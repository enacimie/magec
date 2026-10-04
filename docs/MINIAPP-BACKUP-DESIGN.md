# Diseño: MiniAppBackup

## Visión general

El MiniAppBackup es el componente que gestiona los backups de las mini-apps. Permite crear copias de seguridad de las mini-apps instaladas y restaurarlas en caso de pérdida o corrupción de datos.

## Responsabilidades

1. **Crear** backups de mini-apps
2. **Restaurar** mini-apps desde backups
3. **Gestionar** el historial de backups
4. **Verificar** integridad de backups

## Arquitectura

```
MiniAppBackup
├── BackupCreator (creador de backups)
├── BackupRestorer (restaurador de backups)
├── BackupManager (gestor de backups)
└── IntegrityVerifier (verificador de integridad)
```

## Flujo de backup

```
1. MiniAppBackup.createBackup(miniAppId)
   └── BackupCreator.create(miniAppId)
       └── Comprimir /data/miniapps/{miniAppId}/
       └── Calcular hash
       └── Guardar en /data/miniapps/backups/{miniAppId}/{timestamp}.zip
       └── Retornar ruta del backup
   
2. MiniAppBackup.restoreBackup(miniAppId, backupPath)
   └── BackupRestorer.restore(miniAppId, backupPath)
       └── Verificar integridad
       └── Descomprimir backup
       └── Reemplazar /data/miniapps/{miniAppId}/
       └── Retornar Boolean
```

## Componentes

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
     * Crea un backup de una mini-app.
     */
    suspend fun createBackup(miniAppId: String): String {
        return creator.create(miniAppId)
    }
    
    /**
     * Restaura una mini-app desde un backup.
     */
    suspend fun restoreBackup(miniAppId: String, backupPath: String): Boolean {
        return restorer.restore(miniAppId, backupPath)
    }
    
    /**
     * Obtiene los backups de una mini-app.
     */
    fun getBackups(miniAppId: String): List<BackupInfo> {
        return manager.getBackups(miniAppId)
    }
    
    /**
     * Elimina un backup.
     */
    fun deleteBackup(backupId: String) {
        manager.delete(backupId)
    }
    
    /**
     * Verifica la integridad de un backup.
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
        
        // Calcular hash
        val hash = calculateHash(backupPath)
        
        // Guardar metadata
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
        
        // Verificar integridad
        if (!verifyIntegrity(backupFile)) {
            throw BackupException("Backup integrity check failed")
        }
        
        val targetDir = File(context.filesDir, "miniapps/installed/$miniAppId")
        
        // Eliminar versión actual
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

### Modelos de datos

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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class BackupException(message: String) : Exception(message) {
    class BackupNotFound(message: String) : BackupException(message)
    class RestoreFailed(message: String) : BackupException(message)
    class IntegrityCheckFailed(message: String) : BackupException(message)
    class StorageFull(message: String) : BackupException(message)
}
```

## Rendimiento

### Objetivos

- **Creación de backup:** < 1s para 1MB
- **Restauración:** < 1s para 1MB
- **Verificación de integridad:** < 100ms

### Optimizaciones

1. **Compresión** — ZIP con deflate
2. **Caché de backups** — mantener últimos 5 backups
3. **Limpieza automática** — eliminar backups antiguos

## Seguridad

1. **Verificación de integridad** — hash SHA-256
2. **Límite de tamaño** — backups < 10MB
3. **Límite de backups** — máximo 5 por mini-app
4. **Cifrado opcional** — cifrar backups sensibles

## Próximos pasos

1. Implementar `MiniAppBackup`
2. Implementar `BackupCreator`
3. Implementar `BackupRestorer`
4. Implementar `BackupManager`
5. Implementar `IntegrityVerifier`
6. Tests unitarios
