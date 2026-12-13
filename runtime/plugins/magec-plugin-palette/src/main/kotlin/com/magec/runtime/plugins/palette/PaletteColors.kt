package com.magec.runtime.plugins.palette

import androidx.compose.ui.graphics.Color
import java.util.Locale

/**
 * Hex color parsing for the palette picker. Pure (JVM-testable).
 *
 * Accepted format: `#RRGGBB` or `#AARRGGBB` (upper or lowercase).
 * Everything else is invalid and is reported instead of guessed.
 */
object PaletteColors {

    /** Default palette when the screen does not declare `colors:`. */
    val DEFAULTS = listOf(
        "#F44336", "#E91E63", "#9C27B0", "#673AB7",
        "#3F51B5", "#2196F3", "#03A9F4", "#00BCD4",
        "#009688", "#4CAF50", "#8BC34A", "#CDDC39",
        "#FFEB3B", "#FFC107", "#FF9800", "#FF5721",
    )

    private val HEX = Regex("^#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?$")

    /** Normalizes `#rrggbb` -> `#RRGGBB`, or null when the hex is invalid. */
    fun normalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return if (HEX.matches(trimmed)) trimmed.uppercase(Locale.US) else null
    }

    /**
     * Valid colors from a comma-separated list, normalized and without
     * duplicates (keeping the first appearance order).
     */
    fun parse(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(",")
            .mapNotNull { normalize(it) }
            .distinct()
    }

    /** List entries that are not valid colors (for reporting). */
    fun invalid(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && normalize(it) == null }
            .distinct()
    }

    /** Grid columns (1-6, default 4). */
    fun columns(raw: String?): Int =
        raw?.trim()?.toIntOrNull()?.coerceIn(1, 6) ?: 4

    /** Converts an already-validated hex into a Compose Color. */
    fun toColor(hex: String): Color {
        val clean = hex.removePrefix("#")
        val argb = if (clean.length == 6) "FF$clean" else clean
        // `Color(Int)` interprets 0xAARRGGBB; `Color(ULong)` would treat the
        // number as Compose's raw packing (color-space bits)
        // and would paint garbage: the crash proved it on screen (T28).
        return Color(argb.toLong(16).toInt())
    }
}
