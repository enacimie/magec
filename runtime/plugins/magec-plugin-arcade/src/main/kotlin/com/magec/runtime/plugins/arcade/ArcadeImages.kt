package com.magec.runtime.plugins.arcade

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Image sources for sprites: remote URLs, content URIs (gallery, camera),
 * files and app assets. Same limits as the camera plugin (15 s connect,
 * 30 s read, 15 MB cap). Pure classification is JVM-testable; fetching
 * needs a Context.
 */
object ArcadeImages {

    const val REMOTE_CONNECT_TIMEOUT_MS = 15_000
    const val REMOTE_READ_TIMEOUT_MS = 30_000

    /** Remote downloads above this are refused (they would blow memory). */
    const val MAX_BYTES: Long = 15L * 1024 * 1024

    enum class SourceKind { REMOTE, CONTENT, FILE_URI, PATH, ASSET }

    /** Classifies an image source without touching storage or network. */
    fun sourceKind(source: String): SourceKind {
        val s = source.trim()
        return when {
            s.startsWith("http://", ignoreCase = true) || s.startsWith("https://", ignoreCase = true) ->
                SourceKind.REMOTE
            s.startsWith("content://", ignoreCase = true) -> SourceKind.CONTENT
            s.startsWith("file://", ignoreCase = true) -> SourceKind.FILE_URI
            s.startsWith("assets/", ignoreCase = true) -> SourceKind.ASSET
            else -> SourceKind.PATH
        }
    }

    /**
     * Reads the raw bytes of an image source (call on IO). Remote files
     * honor timeouts, redirects and the size cap; anything else is an
     * honest failure, never a silent empty image.
     */
    fun fetchBytes(context: Context, source: String): Result<ByteArray> {
        if (source.isBlank()) return Result.failure(IllegalArgumentException("arcade: empty image source"))
        return runCatching {
            val kind = sourceKind(source)
            val bytes = when (kind) {
                SourceKind.REMOTE -> downloadRemote(source)
                SourceKind.CONTENT -> context.contentResolver.openInputStream(Uri.parse(source))
                    ?.use { it.readBytes() }
                    ?: throw IOException("cannot open $source")
                SourceKind.FILE_URI -> readCapped(File(Uri.parse(source).path ?: source))
                SourceKind.PATH -> readCapped(File(source))
                SourceKind.ASSET -> context.assets.open(source.removePrefix("assets/").removePrefix("/"))
                    .use { it.readBytes() }
            }
            if (bytes.isEmpty()) throw IOException("empty image: $source")
            bytes
        }
    }

    private fun readCapped(file: File): ByteArray {
        if (!file.isFile) throw IOException("file not found: ${file.path}")
        if (file.length() > MAX_BYTES) throw IOException("image too large: ${file.length()} bytes (max $MAX_BYTES)")
        return file.readBytes()
    }

    private fun downloadRemote(source: String): ByteArray {
        val connection = (URL(source).openConnection() as HttpURLConnection).apply {
            connectTimeout = REMOTE_CONNECT_TIMEOUT_MS
            readTimeout = REMOTE_READ_TIMEOUT_MS
            instanceFollowRedirects = true
        }
        try {
            val code = connection.responseCode
            if (code >= 400) throw IOException("HTTP $code downloading image: $source")
            val declared = connection.contentLengthLong
            if (declared > MAX_BYTES) {
                throw IOException("remote image too large: $declared bytes (max $MAX_BYTES)")
            }
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.size > MAX_BYTES) throw IOException("remote image too large (max $MAX_BYTES)")
            return bytes
        } finally {
            connection.disconnect()
        }
    }
}
