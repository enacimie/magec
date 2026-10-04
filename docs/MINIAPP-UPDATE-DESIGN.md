# Diseño: MiniAppUpdate

## Visión general

El MiniAppUpdate es el componente que gestiona las actualizaciones de las mini-apps. Verifica si hay nuevas versiones disponibles, descarga las actualizaciones y las instala.

## Responsabilidades

1. **Verificar** si hay actualizaciones disponibles
2. **Descargar** actualizaciones
3. **Instalar** actualizaciones
4. **Gestionar** el historial de actualizaciones

## Arquitectura

```
MiniAppUpdate
├── UpdateChecker (verificador de actualizaciones)
├── UpdateDownloader (descargador de actualizaciones)
├── UpdateInstaller (instalador de actualizaciones)
└── UpdateHistory (historial de actualizaciones)
```

## Flujo de actualización

```
1. MiniAppUpdate.checkForUpdates(miniAppId)
   └── UpdateChecker.check(miniAppId)
       └── GET /store/miniapps/{id}
       └── Comparar versiones
       └── Retornar UpdateInfo
   
2. MiniAppUpdate.downloadUpdate(miniAppId)
   └── UpdateDownloader.download(miniAppId)
       └── GET /store/miniapps/{id}/download
       └── Guardar en caché
       └── Retornar ruta del paquete
   
3. MiniAppUpdate.installUpdate(miniAppId)
   └── UpdateInstaller.install(miniAppId)
       └── Verificar paquete
       └── Instalar nueva versión
       └── Actualizar registro
       └── Retornar Boolean
```

## Componentes

### MiniAppUpdate

```kotlin
class MiniAppUpdate(
    private val checker: UpdateChecker,
    private val downloader: UpdateDownloader,
    private val installer: UpdateInstaller,
    private val history: UpdateHistory
) {
    /**
     * Verifica si hay actualizaciones disponibles.
     */
    suspend fun checkForUpdates(miniAppId: String): UpdateInfo {
        return checker.check(miniAppId)
    }
    
    /**
     * Descarga una actualización.
     */
    suspend fun downloadUpdate(miniAppId: String): String {
        return downloader.download(miniAppId)
    }
    
    /**
     * Instala una actualización.
     */
    suspend fun installUpdate(miniAppId: String): Boolean {
        return installer.install(miniAppId)
    }
    
    /**
     * Obtiene el historial de actualizaciones.
     */
    fun getUpdateHistory(miniAppId: String): List<UpdateRecord> {
        return history.get(miniAppId)
    }
    
    /**
     * Verifica si una mini-app está actualizada.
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
        
        // Verificar paquete
        val manifest = getManifest(miniAppId)
        if (!verifier.verify(packagePath, manifest.hash, manifest.signature)) {
            return false
        }
        
        // Instalar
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

### Modelos de datos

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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class UpdateException(message: String) : Exception(message) {
    class CheckFailed(message: String) : UpdateException(message)
    class DownloadFailed(message: String) : UpdateException(message)
    class InstallFailed(message: String) : UpdateException(message)
    class VerificationFailed(message: String) : UpdateException(message)
}
```

## Rendimiento

### Objetivos

- **Verificación:** < 200ms
- **Descarga:** < 5s para 1MB
- **Instalación:** < 500ms

### Optimizaciones

1. **Caché de paquetes** — evitar descargas repetidas
2. **Descarga en segundo plano** — no bloquear UI
3. **Verificación incremental** — solo verificar cambios

## Seguridad

1. **Verificación de hash** — SHA-256
2. **Verificación de firma** — ECDSA
3. **Validación de versión** — no instalar versiones antiguas
4. **Rollback** — revertir en caso de error

## Próximos pasos

1. Implementar `MiniAppUpdate`
2. Implementar `UpdateChecker`
3. Implementar `UpdateDownloader`
4. Implementar `UpdateInstaller`
5. Implementar `UpdateHistory`
6. Tests unitarios
