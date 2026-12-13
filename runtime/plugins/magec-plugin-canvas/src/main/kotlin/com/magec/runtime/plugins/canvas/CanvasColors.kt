package com.magec.runtime.plugins.canvas

/**
 * Utilidades de color puras (parseo/format de ARGB hex) para la paleta y las
 * acciones del plugin.
 */
object CanvasColors {

    /** "#RRGGBB" or "#AARRGGBB" -> ARGB; null when the format is invalid. */
    fun parseArgb(hex: String?): Int? {
        val cleaned = hex?.trim()?.removePrefix("#") ?: return null
        if (cleaned.length != 6 && cleaned.length != 8) return null
        val value = cleaned.toLongOrNull(16) ?: return null
        return if (cleaned.length == 6) {
            (0xFF000000L or value).toInt()
        } else {
            value.toInt()
        }
    }

    fun formatArgb(argb: Int): String = "#%08X".format(java.util.Locale.US, argb)

    /** Paleta por defecto de la pantalla de dibujo (colores con buen contraste). */
    val palette: List<Int> = listOf(
        0xFF000000.toInt(), // negro
        0xFFD32F2F.toInt(), // rojo
        0xFF388E3C.toInt(), // verde
        0xFF1976D2.toInt(), // azul
        0xFFF57C00.toInt(), // naranja
        0xFF7B1FA2.toInt(), // morado
        0xFFFBC02D.toInt(), // amarillo
        0xFF5D4037.toInt(), // brown
    )
}
