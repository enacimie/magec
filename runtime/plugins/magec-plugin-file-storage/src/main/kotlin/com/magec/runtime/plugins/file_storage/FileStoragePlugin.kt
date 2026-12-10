package com.magec.runtime.plugins.file_storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent
import java.io.File

/**
 * Plugin de fábrica: almacén de ficheros de la app.
 *
 * Guarda los ficheros en el espacio privado (`filesDir/magec_files`) y los
 * expone con un `FileProvider` (declarado desde el catálogo) para
 * compartir/exportar. Real: `upload` copia de verdad, `download` devuelve
 * ruta/URI (y base64 si se pide), `delete` borra y `list` lista el disco.
 *
 * Acciones (fuentes: `content://`, `file://` o ruta absoluta):
 * - `upload` (`source`, `name?`) → `{name, bytes, mimeType}`
 * - `download` (`name`, `base64?`) → `{name, path, uri, bytes, mimeType, base64?}`
 * - `delete` (`name`) → `{deleted}`
 * - `list` → `{count, files}` (JSON)
 *
 * Pantalla: `type: plugin`, `plugin: file-storage`, `screen: picker`.
 */
class FileStoragePlugin : MagecPlugin {
    override val id = "file-storage"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null

    override fun configure(config: Map<String, String>) {
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("file-storage.upload") { input ->
            val source = (input.params["source"] ?: input.params["path"] ?: input.params["uri"])
                ?.toString()?.trim()
            if (source.isNullOrEmpty()) {
                ActionResult.Error("file-storage.upload requires 'source'")
            } else {
                upload(source, input.params["name"]?.toString()).fold(
                    onSuccess = { info ->
                        ActionResult.Success(
                            mapOf(
                                "name" to info.name,
                                "bytes" to info.bytes.toString(),
                                "mimeType" to info.mimeType,
                            )
                        )
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo guardar") },
                )
            }
        }

        registry.registerAction("file-storage.download") { input ->
            val name = input.params["name"]?.toString()?.trim()
            if (name.isNullOrEmpty()) {
                ActionResult.Error("file-storage.download requires 'name'")
            } else {
                download(name, base64 = input.params["base64"]?.toString()?.toBooleanStrictOrNull() ?: false).fold(
                    onSuccess = { result ->
                        ActionResult.Success(
                            buildMap {
                                put("name", result.info.name)
                                put("path", result.path)
                                put("uri", result.uri)
                                put("bytes", result.info.bytes.toString())
                                put("mimeType", result.info.mimeType)
                                result.base64?.let { put("base64", it) }
                            }
                        )
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo leer el fichero") },
                )
            }
        }

        registry.registerAction("file-storage.delete") { input ->
            val name = input.params["name"]?.toString()?.trim()
            if (name.isNullOrEmpty()) {
                ActionResult.Error("file-storage.delete requires 'name'")
            } else {
                delete(name).fold(
                    onSuccess = { deleted ->
                        ActionResult.Success(mapOf("deleted" to deleted))
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo borrar") },
                )
            }
        }

        registry.registerAction("file-storage.list") {
            // IO de disco fuera de Main.
            val (count, encoded) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val current = files()
                current.size.toString() to FileStorageCodec.encode(current)
            }
            ActionResult.Success(mapOf("count" to count, "files" to encoded))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "file-storage/picker",
            label = "Ficheros",
        ) { navController: NavController -> FileStoragePickerScreen(navController, this) },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    data class DownloadResult(
        val info: StoredFileInfo,
        val path: String,
        val uri: String,
        val base64: String?,
    )

    fun files(): List<StoredFileInfo> =
        storageDir().listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map { infoOf(it) }
            .orEmpty()

    suspend fun upload(source: String, name: String? = null): Result<StoredFileInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val context = context()
                val fileName = FileStorageSupport.sanitizeName(
                    name ?: FileStorageSupport.nameFromSource(source)
                ).getOrThrow()
                val target = File(storageDir(), fileName)
                val stream = when {
                    source.startsWith("content://") || source.startsWith("file://") ->
                        context.contentResolver.openInputStream(Uri.parse(source))
                    source.startsWith("http://") || source.startsWith("https://") -> {
                        // Conexión con timeouts reales ANTES de conectar: un
                        // servidor caído no debe colgar la coroutine para
                        // siempre (P7).
                        val conn = java.net.URL(source).openConnection() as? java.net.HttpURLConnection
                            ?: throw java.io.IOException("Esquema http(s) no soportado por este transporte")
                        conn.connectTimeout = 15_000
                        conn.readTimeout = 30_000
                        conn.inputStream
                    }
                    source.startsWith("/") -> File(source).inputStream()
                    else -> throw IllegalArgumentException(
                        "Fuente no reconocida: '$source' (content://, file://, http(s):// o ruta absoluta)"
                    )
                } ?: throw java.io.FileNotFoundException("No se pudo abrir la fuente: $source")

                stream.use { input ->
                    // Copia a temporal y renombra: un fallo a medias no deja
                    // un fichero corrupto con el nombre definitivo. El límite
                    // de bytes evita descargas infinitas (P7).
                    val temp = File(storageDir(), "$fileName.part")
                    var written = 0L
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            written += read
                            if (written > MAX_UPLOAD_BYTES) {
                                throw java.io.IOException(
                                    "La fuente supera el límite de ${MAX_UPLOAD_BYTES / (1 shl 20)} MB",
                                )
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                    if (target.exists() && !target.delete()) {
                        temp.delete()
                        throw java.io.IOException("No se pudo reemplazar '${target.name}'")
                    }
                    if (!temp.renameTo(target)) {
                        temp.delete()
                        throw java.io.IOException("No se pudo guardar '${target.name}'")
                    }
                }
                infoOf(target)
            }
        }

    suspend fun download(name: String, base64: Boolean = false): Result<DownloadResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = FileStorageSupport.sanitizeName(name).getOrThrow()
                val file = File(storageDir(), fileName)
                if (!file.isFile) {
                    throw java.io.FileNotFoundException("No existe el fichero '$fileName'")
                }
                val encoded = if (base64) {
                    if (file.length() > FileStorageSupport.MAX_BASE64_BYTES) {
                        throw IllegalArgumentException(
                            "file-storage.download: '${file.name}' supera " +
                                "${FileStorageSupport.formatSize(FileStorageSupport.MAX_BASE64_BYTES.toLong())}; " +
                                "usa 'uri' o 'path' en lugar de base64"
                        )
                    }
                    Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                } else {
                    null
                }
                DownloadResult(
                    info = infoOf(file),
                    path = file.absolutePath,
                    uri = contentUri(file).toString(),
                    base64 = encoded,
                )
            }
        }

    suspend fun delete(name: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = FileStorageSupport.sanitizeName(name).getOrThrow()
            val file = File(storageDir(), fileName)
            if (!file.exists()) false else file.delete()
        }
    }

    /** URI compartible del fichero (FileProvider declarado en el catálogo). */
    fun contentUri(file: File): Uri =
        FileProvider.getUriForFile(context(), "${context().packageName}.magec.files", file)

    fun shareIntent(file: File): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = FileStorageSupport.mimeFor(file.name)
            putExtra(Intent.EXTRA_STREAM, contentUri(file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    /** Intent de compartir de un fichero por nombre, o null si no existe. */
    fun shareIntentFor(name: String): Intent? {
        val sanitized = FileStorageSupport.sanitizeName(name).getOrNull() ?: return null
        val file = File(storageDir(), sanitized)
        return if (file.isFile) shareIntent(file) else null
    }

    private fun infoOf(file: File): StoredFileInfo = StoredFileInfo(
        name = file.name,
        bytes = file.length(),
        modifiedAt = file.lastModified(),
        mimeType = FileStorageSupport.mimeFor(file.name),
    )

    private fun storageDir(): File {
        val dir = File(context().filesDir, "magec_files")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()

    private companion object {
        /** Techo de subida: 128 MB (coherente con `FormMedia` de los forms). */
        const val MAX_UPLOAD_BYTES = 128L shl 20
    }
}
