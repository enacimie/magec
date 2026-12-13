package com.magec.runtime.plugins.palette

import androidx.compose.ui.graphics.Color
import java.util.Locale

/**
 * Parseo de colores hex para el selector de paleta. Puro (JVM-testable).
 *
 * Accepted format: `#RRGGBB` or `#AARRGGBB` (upper or lowercase).
 * Everything else is invalid and is reported instead of guessed.
 */
object PaletteColors {

    /** Paleta por defecto cuando la pantalla no declara `colors:`. */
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
     * Colores válidos de una lista separada por comas, normalizados y sin
     * duplicates (keeping the first appearance order).
     */
    fun parse(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(",")
            .mapNotNull { normalize(it) }
            .distinct()
    }

    /** Entradas de la lista que no son colores válidos (para informar). */
    fun invalid(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && normalize(it) == null }
            .distinct()
    }

    /** Columnas de la cuadrícula (1–6, defecto 4). */
    fun columns(raw: String?): Int =
        raw?.trim()?.toIntOrNull()?.coerceIn(1, 6) ?: 4

    /** Convierte un hex ya validado a Color de Compose. */
    fun toColor(hex: String): Color {
        val clean = hex.removePrefix("#")
        val argb = if (clean.length == 6) "FF$clean" else clean
        // `Color(Int)` interprets 0xAARRGGBB; `Color(ULong)` would treat the
        // número como el empaquetado crudo de Compose (bits de color space)
        // and would paint garbage: the crash proved it on screen (T28).
        return Color(argb.toLong(16).toInt())
    }
}
