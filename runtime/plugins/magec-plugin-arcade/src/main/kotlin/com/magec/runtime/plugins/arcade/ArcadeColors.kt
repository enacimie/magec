package com.magec.runtime.plugins.arcade

/**
 * Sprite color: strict hex plus a deterministic per-face palette
 * (pure, JVM-testable; no Android dependencies).
 */
object ArcadeColors {

    /** "#RRGGBB" or "#AARRGGBB" → ARGB Int, or null when invalid. */
    fun parseArgb(raw: String?): Int? {
        val hex = raw?.trim()?.removePrefix("#") ?: return null
        if (hex.length != 6 && hex.length != 8) return null
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val value = hex.toLongOrNull(16) ?: return null
        return if (hex.length == 6) (0xFF000000L or value).toInt() else value.toInt()
    }

    fun formatArgb(argb: Int): String =
        "#%08X".format(argb)

    /**
     * Deterministic color for a card face (same text → same color on any
     * device and run).
     */
    fun faceColor(face: String): Int {
        val hue = ((face.hashCode() % 360) + 360) % 360
        return hsvToArgb(hue.toFloat(), 0.55f, 0.85f)
    }

    private fun hsvToArgb(h: Float, s: Float, v: Float): Int {
        val c = v * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val toByte = { f: Float -> ((f + m) * 255f).toInt().coerceIn(0, 255) }
        return (0xFF shl 24) or (toByte(r) shl 16) or (toByte(g) shl 8) or toByte(b)
    }
}
