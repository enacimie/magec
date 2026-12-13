package com.magec.runtime.plugins.camera

import java.util.Locale

/**
 * Image geometry and metadata. Pure (JVM-testable): the plugin supplies the
 * Android decoding ([ImageOps]).
 */
object CameraSupport {

    val MAX_SIZE_RANGE = 16..4096
    val QUALITY_RANGE = 10..100

    /**
     * BitmapFactory's `inSampleSize`: the largest power of two that leaves the
     * image above (or equal to) [target] on both sides.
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

    /** Final size fitted to [maxSize] preserving the aspect ratio. */
    fun scaledSize(width: Int, height: Int, maxSize: Int): Pair<Int, Int> {
        require(width > 0 && height > 0) { "image dimensions must be > 0, got ${width}x$height" }
        require(maxSize > 0) { "maxSize must be > 0, got $maxSize" }
        val longest = maxOf(width, height)
        if (longest <= maxSize) return width to height
        val scale = maxSize.toDouble() / longest
        return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
    }

    /** MIME by extension; JPEG when it cannot be known. */
    fun mimeFor(name: String?): String = when (name?.substringAfterLast('.', "")?.lowercase(Locale.US)) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "heic", "heif" -> "image/heic"
        "bmp" -> "image/bmp"
        "jpg", "jpeg", "" -> "image/jpeg"
        else -> "image/jpeg"
    }

    /** File extension consistent with [mimeType]. */
    fun extensionFor(mimeType: String): String = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        else -> "jpg"
    }

    /** Approximate length of the Base64 encoding of [bytes] bytes. */
    fun base64Length(bytes: Int): Int = ((bytes + 2) / 3) * 4

    /** Human-readable size in binary units, in neutral English for logs/UI. */
    fun humanBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }

    /** Integer of a parameter (`String`/`Number`) bounded to [range]. */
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
