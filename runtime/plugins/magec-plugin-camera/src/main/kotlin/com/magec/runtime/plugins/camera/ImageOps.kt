package com.magec.runtime.plugins.camera

import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.net.URL

/**
 * Decodificación y conversión de imágenes en el dispositivo.
 *
 * Acepta `content://`, `file://`, rutas absolutas y `http(s)://` (descarga
 * directa). Nada de dependencias nuevas: la orientación se lee de MediaStore
 * cuando la URI lo permite.
 */
object ImageOps {

    /** Metadatos de una imagen sin decodificarla por completo. */
    data class Info(
        val width: Int,
        val height: Int,
        /** Tamaño en octetos, o -1 si la fuente no lo informa. */
        val bytes: Long,
        val mimeType: String,
    ) {
        val sizeLabel: String get() = if (bytes >= 0) CameraSupport.humanBytes(bytes) else "tamaño desconocido"
    }

    /** URI utilizable con `ContentResolver` a partir de una fuente declarada. */
    fun uriFor(context: Context, source: String): Uri = when (CameraSupport.sourceKind(source)) {
        CameraSupport.SourceKind.CONTENT,
        CameraSupport.SourceKind.FILE_URI,
        CameraSupport.SourceKind.REMOTE,
        -> Uri.parse(source)

        CameraSupport.SourceKind.PATH -> {
            val file = File(source)
            if (!file.exists()) throw FileNotFoundException("No existe el fichero de imagen: $source")
            Uri.fromFile(file)
        }

        CameraSupport.SourceKind.UNKNOWN -> throw IllegalArgumentException(
            "Fuente de imagen no reconocida: '$source' (usa content://, file://, http(s):// o una ruta absoluta)"
        )
    }

    private fun open(context: Context, source: String): InputStream {
        val uri = uriFor(context, source)
        return if (CameraSupport.sourceKind(source) == CameraSupport.SourceKind.REMOTE) {
            URL(source).openStream()
        } else {
            context.contentResolver.openInputStream(uri)
                ?: throw FileNotFoundException("No se pudo abrir la imagen: $source")
        }
    }

    /** Dimensiones y tamaño sin cargar los píxeles. */
    fun info(context: Context, source: String): Info {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(context, source).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw java.io.IOException("No se pudo leer la imagen: $source")
        }
        return Info(
            width = bounds.outWidth,
            height = bounds.outHeight,
            bytes = sizeOf(context, source),
            mimeType = bounds.outMimeType ?: CameraSupport.mimeFor(displayName(context, source)),
        )
    }

    /**
     * Decodifica la imagen ajustada a [maxSize] (lado mayor, en píxeles),
     * con muestreo previo para no cargar el original completo en memoria y
     * rotación aplicada según MediaStore.
     */
    fun decode(context: Context, source: String, maxSize: Int = 1024): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(context, source).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw java.io.IOException("No se pudo leer la imagen: $source")
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = CameraSupport.sampleSize(bounds.outWidth, bounds.outHeight, maxSize)
        }
        val decoded = open(context, source).use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw java.io.IOException("No se pudo decodificar la imagen: $source")

        val (targetWidth, targetHeight) = CameraSupport.scaledSize(decoded.width, decoded.height, maxSize)
        val scaled = if (targetWidth == decoded.width && targetHeight == decoded.height) {
            decoded
        } else {
            Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true)
        }

        val orientation = orientationOf(context, uriFor(context, source))
        return if (orientation == 0) scaled else rotate(scaled, orientation)
    }

    /** Codifica a JPEG y devuelve (base64 sin saltos de línea, octetos). */
    fun toJpegBase64(bitmap: Bitmap, quality: Int = 85): Pair<String, Int> {
        val stream = ByteArrayOutputStream()
        val compressed = bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(CameraSupport.QUALITY_RANGE.first, CameraSupport.QUALITY_RANGE.last), stream)
        if (!compressed) {
            throw java.io.IOException("El dispositivo no pudo comprimir la imagen como JPEG")
        }
        val bytes = stream.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP) to bytes.size
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun orientationOf(context: Context, uri: Uri): Int = try {
        query(context, uri, MediaStore.Images.Media.ORIENTATION)?.toIntOrNull() ?: 0
    } catch (_: Exception) {
        0
    }

    private fun sizeOf(context: Context, source: String): Long {
        if (CameraSupport.sourceKind(source) == CameraSupport.SourceKind.PATH) {
            return File(source).length()
        }
        val fromProvider = try {
            query(context, uriFor(context, source), OpenableColumns.SIZE)?.toLongOrNull()
        } catch (_: Exception) {
            null
        }
        if (fromProvider != null && fromProvider > 0) return fromProvider
        return try {
            open(context, source).use { stream ->
                var total = 0L
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                }
                total
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun displayName(context: Context, source: String): String? = try {
        query(context, uriFor(context, source), OpenableColumns.DISPLAY_NAME)
    } catch (_: Exception) {
        null
    }

    private fun query(context: Context, uri: Uri, column: String): String? {
        var cursor: Cursor? = null
        return try {
            cursor = context.contentResolver.query(uri, arrayOf(column), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(column)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        } finally {
            cursor?.close()
        }
    }
}
