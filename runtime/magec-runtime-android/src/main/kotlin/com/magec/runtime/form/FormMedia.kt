package com.magec.runtime.form

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
        val dest = File(dir, "${UUID.randomUUID()}.$ext")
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
}
