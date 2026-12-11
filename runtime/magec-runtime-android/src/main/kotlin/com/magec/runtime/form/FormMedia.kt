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
 * Importación de ficheros elegidos en formularios (`image`, `file`) al
 * almacenamiento privado de la app (T4).
 *
 * El valor que se guarda en Room es la **ruta del fichero copiado**: copiar
 * libera la dependencia del permiso temporal del picker (que `GetContent`
 * no persiste) y de que el origen se borre después. [persist] corre en IO
 * (lee el `ContentResolver`); lanza [IOException] si la fuente no puede
 * abrirse o se excede [maxBytes], y deja el parcial borrado.
 */
object FormMedia {

    /** Techo para imágenes: 32 MB. */
    const val MAX_IMAGE_BYTES = 32L shl 20

    /** Techo para ficheros genéricos: 128 MB. */
    const val MAX_FILE_BYTES = 128L shl 20

    private const val DIR = "magec_form_media"

    /**
     * Nombre del fichero destino: preserva el nombre legible del origen
     * (sanitizado, acotado) con un prefijo único para evitar colisiones
     * (T27: sin él `storedName` mostraba solo un UUID, tan opaco como la
     * ruta). Visible para tests: [destFileName].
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

    /** Nombre legible del origen (DISPLAY_NAME; fallback al último segmento). */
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

    /** Nombre de mostrar para un valor ya persistido (ruta devuelta por [persist]). */
    fun storedName(path: String?): String =
        path?.let { File(it).name } ?: ""

    /**
     * Abre un fichero persistido con una app del sistema (T27): URI de
     * `FileProvider` (autoridad `<packageName>.magec.files`, declarada por el
     * pipeline cuando la app tiene campos `file` o el plugin `file-storage`) +
     * `ACTION_VIEW` con MIME por extensión y permiso de lectura concedido.
     * Devuelve `null` si lanzó, o el motivo legible para anunciarlo por
     * snackbar — nunca silencio: fichero borrado, URI fuera del provider o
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
