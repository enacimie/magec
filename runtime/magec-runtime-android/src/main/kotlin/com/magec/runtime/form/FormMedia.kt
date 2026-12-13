package com.magec.runtime.form

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Import of files chosen in forms (`image`, `file`) into the
 * app's private storage (T4).
 *
 * The value stored in Room is the **path of the copied file**: copying
 * releases the dependency on the picker's temporary permission (which `GetContent`
 * does not persist) and on the source being deleted later. [persist] runs on IO
 * (reads the `ContentResolver`); throws [IOException] when the source cannot
 * be opened or exceeds [maxBytes], and leaves the partial file deleted.
 */
object FormMedia {

    /** Cap for images: 32 MB. */
    const val MAX_IMAGE_BYTES = 32L shl 20

    /** Cap for generic files: 128 MB. */
    const val MAX_FILE_BYTES = 128L shl 20

    private const val DIR = "magec_form_media"

    /**
     * Name of the destination file: preserves the readable source name
     * (sanitized, bounded) with a unique prefix to avoid collisions
     * (T27: without it `storedName` showed only a UUID, as opaque as the
     * path). Visible for tests: [destFileName].
     */
    internal fun destFileName(originalName: String, ext: String, token: String): String {
        val base = originalName
            .substringBeforeLast('.')
            .map { if (it.isLetterOrDigit() || it in " .-_") it else '_' }
            .joinToString("")
            .trim()
            .take(48)
            .ifEmpty { "archivo" }
        return if (ext.isEmpty()) "$token-$base" else "$token-$base.$ext"
    }

    suspend fun persist(
        context: Context,
        uri: Uri,
        maxBytes: Long = MAX_FILE_BYTES,
    ): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = displayName(context, uri)
        val ext = name.substringAfterLast('.', "")
            .lowercase()
            .takeIf { it.isNotEmpty() && it.length <= 8 && it.all { c -> c.isLetterOrDigit() } }
            ?: "bin"
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        val dest = File(
            dir,
            destFileName(name, ext, UUID.randomUUID().toString().take(8)),
        )
        var written = 0L
        try {
            val input = resolver.openInputStream(uri)
                ?: throw IOException("No se pudo leer el fichero seleccionado")
            input.use { src ->
                dest.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = src.read(buffer)
                        if (read == -1) break
                        written += read
                        if (written > maxBytes) {
                            throw IOException(
                                "El fichero supera el límite de ${maxBytes / (1 shl 20)} MB",
                            )
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }
        } catch (error: Throwable) {
            dest.delete()
            throw error
        }
        dest.absolutePath
    }

    /** Readable name of the source (DISPLAY_NAME; fallback to the last segment). */
    fun displayName(context: Context, uri: Uri): String {
        if (uri.scheme == null || uri.scheme == "file") {
            return uri.lastPathSegment ?: uri.toString()
        }
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0)
            }
        }
        return uri.lastPathSegment ?: uri.toString()
    }

    /** Name to display for an already persisted value (path returned by [persist]). */
    fun storedName(path: String?): String =
        path?.let { File(it).name } ?: ""

    /**
     * Opens a persisted file with a system app (T27): `FileProvider` URI
     * (authority `<packageName>.magec.files`, declared by the pipeline
     * when the app has `file` fields or the `file-storage` plugin) +
     * `ACTION_VIEW` with MIME by extension and read permission granted.
     * Returns `null` when it fired, or the readable reason to announce via
     * snackbar - never silence: deleted file, URI outside the provider or
     * ninguna app capaz de abrirlo.
     */
    fun open(context: Context, path: String): String? {
        val file = File(path)
        if (!file.isFile) return "El fichero ya no está en el dispositivo"
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.magec.files", file)
        } catch (error: IllegalArgumentException) {
            return "El fichero no está en el almacenamiento compartible de la app"
        }
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(intent)
            null
        } catch (error: ActivityNotFoundException) {
            "Ninguna app puede abrir este fichero (${file.extension.ifEmpty { "sin extensión" }})"
        }
    }
}
