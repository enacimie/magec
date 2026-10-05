package com.magec.runtime.plugins.camera

import java.util.Locale

/**
 * Geometría y metadatos de imagen. Puro (JVM-testable): el plugin aporta la
 * decodificación Android ([ImageOps]).
 */
object CameraSupport {

    val MAX_SIZE_RANGE = 16..4096
    val QUALITY_RANGE = 10..100

    /**
     * `inSampleSize` de BitmapFactory: la mayor potencia de dos que deja la
     * imagen por encima (o igual) de [target] en ambos lados.
     */
    fun sampleSize(width: Int, height: Int, target: Int): Int {
        require(width > 0 && height > 0) { "image dimensions must be > 0, got ${width}x$height" }
        require(target > 0) { "target must be > 0, got $target" }
        var sample = 1
        while (width / (sample * 2) >= target && height / (sample * 2) >= target) {
            sample *= 2
        }
        return sample
    }

    /** Tamaño final ajustado a [maxSize] conservando la proporción. */
    fun scaledSize(width: Int, height: Int, maxSize: Int): Pair<Int, Int> {
        require(width > 0 && height > 0) { "image dimensions must be > 0, got ${width}x$height" }
        require(maxSize > 0) { "maxSize must be > 0, got $maxSize" }
        val longest = maxOf(width, height)
        if (longest <= maxSize) return width to height
        val scale = maxSize.toDouble() / longest
        return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
    }

    /** MIME por extensión; JPEG cuando no se puede saber. */
    fun mimeFor(name: String?): String = when (name?.substringAfterLast('.', "")?.lowercase(Locale.US)) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "heic", "heif" -> "image/heic"
        "bmp" -> "image/bmp"
        "jpg", "jpeg", "" -> "image/jpeg"
        else -> "image/jpeg"
    }

    /** Extensión de fichero coherente con [mimeType]. */
    fun extensionFor(mimeType: String): String = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        else -> "jpg"
    }

    /** Longitud aproximada de la codificación Base64 de [bytes] octetos. */
    fun base64Length(bytes: Int): Int = ((bytes + 2) / 3) * 4

    /** Tamaño legible en unidades binarias, en inglés neutro para logs/UI. */
    fun humanBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }

    /** Entero de un parámetro (`String`/`Number`) acotado a [range]. */
    fun intParam(value: Any?, default: Int, range: IntRange): Int {
        val parsed = when (value) {
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull()
            else -> null
        } ?: default
        return parsed.coerceIn(range.first, range.last)
    }

    /** Fuente de imagen aceptada: URI (`content://`, `file://`, `http(s)://`) o ruta. */
    fun sourceKind(source: String): SourceKind = when {
        source.startsWith("content://") -> SourceKind.CONTENT
        source.startsWith("file://") -> SourceKind.FILE_URI
        source.startsWith("http://") || source.startsWith("https://") -> SourceKind.REMOTE
        source.startsWith("/") -> SourceKind.PATH
        else -> SourceKind.UNKNOWN
    }

    enum class SourceKind { CONTENT, FILE_URI, PATH, REMOTE, UNKNOWN }
}
