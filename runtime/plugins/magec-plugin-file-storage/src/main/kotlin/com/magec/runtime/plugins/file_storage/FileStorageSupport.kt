package com.magec.runtime.plugins.file_storage

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

/** Metadatos de un fichero almacenado en el espacio privado de la app. */
@Serializable
data class StoredFileInfo(
    val name: String,
    val bytes: Long,
    val modifiedAt: Long,
    val mimeType: String,
)

/** Codec of the `list` response. */
object FileStorageCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(files: List<StoredFileInfo>): String = json.encodeToString(files)

    fun decode(raw: String?): List<StoredFileInfo> =
        if (raw.isNullOrBlank()) emptyList() else json.decodeFromString(raw)
}

/** Validación de nombres y metadatos. Puro (JVM-testable). */
object FileStorageSupport {

    const val MAX_NAME_LENGTH = 120

    /** Tope para devolver contenido en base64 (evita OOM en cadenas). */
    const val MAX_BASE64_BYTES = 5 * 1024 * 1024

    private val ILLEGAL_CHARS = listOf('<', '>', ':', '"', '|', '?', '*')

    /**
     * Nombre seguro: sin rutas (`/`, `\\`), sin `.`/`..`, sin caracteres
     * reservados. Es la defensa contra path traversal en un nombre que llega
     * of an action or of the UI.
     */
    fun sanitizeName(raw: String?): Result<String> {
        val name = raw?.trim().orEmpty()
        if (name.isEmpty()) {
            return Result.failure(IllegalArgumentException("file-storage: falta el nombre del fichero"))
        }
        if (name.length > MAX_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("file-storage: el nombre supera $MAX_NAME_LENGTH caracteres")
            )
        }
        if (name.contains('/') || name.contains('\\')) {
            return Result.failure(
                IllegalArgumentException("file-storage: el nombre no puede contener rutas: '$name'")
            )
        }
        if (name == "." || name == "..") {
            return Result.failure(IllegalArgumentException("file-storage: nombre reservado '$name'"))
        }
        val illegal = name.filter { it in ILLEGAL_CHARS }
        if (illegal.isNotEmpty()) {
            return Result.failure(
                IllegalArgumentException("file-storage: caracteres no permitidos en '$name': $illegal")
            )
        }
        return Result.success(name)
    }

    /** Nombre por defecto a partir de la fuente (último segmento con sentido). */
    fun nameFromSource(source: String): String {
        val withoutQuery = source.substringBefore('?').substringBefore('#')
        val pathPart = if (withoutQuery.contains("://")) {
            // Solo la parte tras el host: `https://x.com` no tiene nombre de fichero.
            withoutQuery.substringAfter("://").substringAfter('/', missingDelimiterValue = "")
        } else {
            withoutQuery
        }
        val segment = pathPart.trimEnd('/').substringAfterLast('/')
        return segment.ifEmpty { "fichero" }
    }

    fun mimeFor(name: String): String =
        when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
            "txt", "md", "log" -> "text/plain"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "mp4" -> "video/mp4"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
    }
}
