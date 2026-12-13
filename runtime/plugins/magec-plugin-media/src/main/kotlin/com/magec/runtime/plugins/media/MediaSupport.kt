package com.magec.runtime.plugins.media

import java.util.Locale

/**
 * Player utilities. Pure (JVM-testable): the plugin supplies the
 * `MediaPlayer` and the video surface.
 */
object MediaSupport {

    /** Where the media comes from. */
    enum class SourceKind { LOCAL, CONTENT, REMOTE, UNKNOWN }

    private val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "webm", "mkv", "3gp", "mov", "avi", "ts")

    fun sourceKind(source: String): SourceKind = when {
        source.startsWith("content://") -> SourceKind.CONTENT
        // A file:// is a local path with a scheme: setDataSource(Context, Uri)
        // does not resolve it through ContentResolver (it would fail in prepare()); it is passed
        // as a scheme-less path.
        source.startsWith("file://") -> SourceKind.LOCAL
        source.startsWith("http://") || source.startsWith("https://") -> SourceKind.REMOTE
        source.startsWith("/") -> SourceKind.LOCAL
        else -> SourceKind.UNKNOWN
    }

    /** Visible name of a source (last segment, no query). */
    fun displayName(source: String): String {
        val withoutQuery = source.substringBefore('?').substringBefore('#')
        return withoutQuery.trimEnd('/').substringAfterLast('/').ifEmpty { source }
    }

    /** True when the extension (or the data source) suggests video. */
    fun looksLikeVideo(source: String): Boolean {
        val extension = displayName(source).substringAfterLast('.', "").lowercase(Locale.US)
        return extension in VIDEO_EXTENSIONS
    }

    /**
     * `0:42`, `1:03:20`; `"--"` when the position is not yet valid
     * (MediaPlayer devuelve -1 antes de preparar).
     */
    fun formatTime(positionMs: Int): String {
        if (positionMs < 0) return "—"
        val totalSeconds = positionMs / 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /** Readable duration for action results (`"3:20"` or `"0:00"`). */
    fun describeDuration(durationMs: Int): String = formatTime(durationMs)
}

/** Media plugin configuration declared in app.yaml. */
data class MediaConfig(
    val autoPlay: Boolean = true,
    val loop: Boolean = false,
    val volume: Float = 1f,
) {
    companion object {
        fun from(config: Map<String, String>): MediaConfig = MediaConfig(
            autoPlay = config["autoPlay"]?.trim()?.toBooleanStrictOrNull() ?: true,
            loop = config["loop"]?.trim()?.toBooleanStrictOrNull() ?: false,
            volume = (config["volume"]?.trim()?.toFloatOrNull() ?: 1f).coerceIn(0f, 1f),
        )
    }
}
