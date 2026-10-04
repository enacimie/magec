# Diseño: MiniAppManager

## Visión general

El MiniAppManager es el componente responsable de descargar, verificar e instalar mini-apps desde el store interno. Gestiona el ciclo de vida completo de las mini-apps: descarga, verificación, instalación, actualización y desinstalación.

## Responsabilidades

1. **Descargar** paquetes de mini-apps desde el store
2. **Verificar** integridad (hash) y autenticidad (firma)
3. **Instalar** mini-apps en el directorio local
4. **Actualizar** mini-apps instaladas
5. **Desinstalar** mini-apps
6. **Gestionar** el caché de paquetes

## Arquitectura

```
MiniAppManager
├── DownloadManager (descarga HTTP)
├── VerificationManager (verificación hash/firma)
├── InstallationManager (instalación/desinstalación)
├── UpdateManager (actualización)
└── CacheManager (caché de paquetes)
```

## Flujo de instalación

```
1. MiniAppManager.install(miniAppId)
   └── DownloadManager.download(miniAppId)
       └── GET /store/miniapps/{id}/download
       └── Guardar en /data/miniapps/cache/{id}.zip
   
2. VerificationManager.verify(packagePath, expectedHash, signature)
   └── Calcular hash SHA-256 del paquete
   └── Comparar con expectedHash
   └── Verificar firma ECDSA con clave pública
   └── Retornar Boolean
   
3. InstallationManager.install(packagePath, miniAppId)
   └── Descomprimir ZIP en /data/miniapps/installed/{id}/
   └── Leer manifest.json
   └── Validar estructura
   └── Registrar en MiniAppRegistry
   
4. CacheManager.cleanup(miniAppId)
   └── Eliminar paquete de caché
```

## Componentes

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
     * Instala una mini-app desde el store.
     */
    suspend fun install(miniAppId: String): MiniApp {
        // 1. Descargar paquete
        val packagePath = download(miniAppId)
        
        // 2. Verificar integridad
        val manifest = getManifest(miniAppId)
        if (!verifier.verify(packagePath, manifest.hash, manifest.signature)) {
            throw MiniAppException("Verification failed for $miniAppId")
        }
        
        // 3. Instalar
        installPackage(packagePath, miniAppId)
        
        // 4. Registrar
        val miniApp = MiniApp(
            id = manifest.id,
            name = manifest.name,
            version = manifest.version,
            description = manifest.description,
            icon = manifest.icon,
            isEnabled = true
        )
        registry.register(miniApp)
        
        // 5. Limpiar caché
        cacheManager.remove(miniAppId)
        
        return miniApp
    }
    
    /**
     * Actualiza una mini-app instalada.
     */
    suspend fun update(miniAppId: String): MiniApp {
        // Desinstalar versión actual
        uninstall(miniAppId)
        // Instalar nueva versión
        return install(miniAppId)
    }
    
    /**
     * Desinstalar una mini-app.
     */
    suspend fun uninstall(miniAppId: String) {
        // Eliminar directorio
        val dir = File(context.filesDir, "miniapps/installed/$miniAppId")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        
        // Desregistrar
        registry.unregister(miniAppId)
    }
    
    /**
     * Verifica si una mini-app está instalada.
     */
    fun isInstalled(miniAppId: String): Boolean {
        val dir = File(context.filesDir, "miniapps/installed/$miniAppId")
        return dir.exists() && File(dir, "manifest.json").exists()
    }
    
    /**
     * Obtiene las mini-apps instaladas.
     */
    fun getInstalled(): List<MiniApp> {
        return registry.getAll()
    }
    
    /**
     * Descarga un paquete desde el store.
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
     * Obtiene el manifiesto de una mini-app.
     */
    private suspend fun getManifest(miniAppId: String): MiniAppManifest {
        return httpClient.getJson(
            url = "$STORE_URL/miniapps/$miniAppId",
            type = MiniAppManifest::class.java
        )
    }
    
    /**
     * Instala un paquete en el directorio local.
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
     * Verifica la integridad y autenticidad de un paquete.
     */
    fun verify(packagePath: String, expectedHash: String, signature: String): Boolean {
        // 1. Verificar hash SHA-256
        val actualHash = calculateHash(packagePath)
        if (actualHash != expectedHash) {
            return false
        }
        
        // 2. Verificar firma ECDSA
        return verifySignature(packagePath, signature, PUBLIC_KEY)
    }
    
    /**
     * Calcula el hash SHA-256 de un archivo.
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
     * Verifica la firma ECDSA de un archivo.
     */
    private fun verifySignature(filePath: String, signature: String, publicKey: String): Boolean {
        // Implementación de verificación ECDSA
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
     * Añade un paquete al caché.
     */
    fun put(miniAppId: String, packagePath: String) {
        val dest = File(cacheDir, "$miniAppId.zip")
        File(packagePath).copyTo(dest, overwrite = true)
        cleanup()
    }
    
    /**
     * Obtiene un paquete del caché.
     */
    fun get(miniAppId: String): String? {
        val file = File(cacheDir, "$miniAppId.zip")
        return if (file.exists()) file.absolutePath else null
    }
    
    /**
     * Elimina un paquete del caché.
     */
    fun remove(miniAppId: String) {
        File(cacheDir, "$miniAppId.zip").delete()
    }
    
    /**
     * Limpia el caché si excede el tamaño máximo.
     */
    private fun cleanup() {
        val files = cacheDir.listFiles() ?: return
        val totalSize = files.sumOf { it.length() }
        
        if (totalSize > maxCacheSize) {
            // Eliminar archivos más antiguos
            files.sortedBy { it.lastModified() }
                .takeWhile { totalSize - it.length() > maxCacheSize }
                .forEach { it.delete() }
        }
    }
}
```

## Estructura de directorios

```
/data/miniapps/
├── cache/                    # Paquetes descargados
│   └── {miniapp-id}.zip
├── installed/                # Mini-apps instaladas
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
└── registry.json             # Registro de mini-apps instaladas
```

## Manejo de errores

```kotlin
sealed class MiniAppException(message: String) : Exception(message) {
    class DownloadFailed(message: String) : MiniAppException(message)
    class VerificationFailed(message: String) : MiniAppException(message)
    class InstallationFailed(message: String) : MiniAppException(message)
    class MiniAppNotFound(message: String) : MiniAppException(message)
    class InvalidManifest(message: String) : MiniAppException(message)
}
```

## Seguridad

1. **Verificación de hash** — SHA-256 del paquete
2. **Verificación de firma** — ECDSA con clave pública del store
3. **Validación de estructura** — manifest.json válido
4. **Límite de tamaño** — paquetes < 10MB
5. **Sandbox** — las mini-apps no pueden acceder a código nativo

## Rendimiento

### Objetivos

- **Descarga:** < 5s para 1MB
- **Verificación:** < 100ms
- **Instalación:** < 500ms

### Optimizaciones

1. **Caché de paquetes** — evitar descargas repetidas
2. **Descarga en segundo plano** — no bloquear UI
3. **Compresión** — paquetes ZIP comprimidos
4. **Incremental** — solo descargar cambios

## Próximos pasos

1. Implementar `MiniAppManager`
2. Implementar `MiniAppVerifier`
3. Implementar `CacheManager`
4. Tests unitarios
5. Tests de integración
