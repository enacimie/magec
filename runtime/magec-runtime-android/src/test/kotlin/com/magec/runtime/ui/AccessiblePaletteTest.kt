package com.magec.runtime.ui

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * JVM tests for the contrast math behind [buildAccessiblePalette]. The dark
 * branch must carry the same AAA (7:1) guarantee as the light branch for
 * every text/background pair the app renders, and it must additionally keep
 * the brand distinguishable from the dark surface (WCAG 1.4.11). Both were
 * real defects found by sampling a generated app on the emulator: white on the
 * default blue is 5.17:1, and a naive "darken toward white text" fix leaves the
 * button at 2.4:1 from the page background.
 */
class AccessiblePaletteTest {

    private val darkSurface = Color(0xFF1C1B1F)

    private val brands = listOf(
        // default app.yaml theme
        Color(0xFF2563EB) to Color(0xFF7C3AED),
        // taskflow theme (dark brand colors)
        Color(0xFF1B5E20) to Color(0xFF0D47A1),
        // pathological mid-luminance grays (worst case for both directions)
        Color(0xFF7F7F7F) to Color(0xFF808080),
        // brand pair whose primary passes with black text and whose secondary inverts
        Color(0xFF003049) to Color(0xFF219EBC),
    )

    private fun checkAllPairs(primary: Color, secondary: Color, isDark: Boolean) {
        val p = buildAccessiblePalette(primary, secondary, Color.White, isDark)
        val pairs = listOf(
            "onPrimary/primary" to (p.onPrimary to p.primary),
            "onSecondary/secondary" to (p.onSecondary to p.secondary),
            "onSurface/surface" to (p.onSurface to p.surface),
            "onSurfaceVariant/surface" to (p.onSurfaceVariant to p.surface),
            "onError/error" to (p.onError to p.error),
            // text-role slots: the brand and error colors painted directly on
            // the surface (TextButton labels, dialog buttons, validation
            // messages, section headings, chart marks).
            "primaryText/surface" to (p.primaryText to p.surface),
            "secondaryText/surface" to (p.secondaryText to p.surface),
            "errorText/surface" to (p.errorText to p.surface),
            "inverseOnSurface/inverseSurface" to (Color(0xFFE6E1E5) to Color(0xFF1C1B1F)),
        )
        for ((name, pair) in pairs) {
            val ratio = ContrastMath.contrastRatio(pair.first, pair.second)
            assertTrue(
                ratio >= 7.0,
                "dark=$isDark pair $name ratio ${"%.3f".format(ratio)} (${pair.first}, ${pair.second})"
            )
        }
        // component visibility: the button background must not merge into the page
        for ((role, bg) in listOf("primary" to p.primary, "secondary" to p.secondary)) {
            if (bg == p.surface) continue
            val boundary = ContrastMath.contrastRatio(bg, p.surface)
            assertTrue(
                boundary >= 3.0 || bg == p.onPrimary || bg == p.onSecondary,
                "dark=$isDark $role background vs surface $boundary"
            )
        }
    }

    @Test
    fun `light theme keeps the AAA guarantee for every brand pair`() {
        for ((primary, secondary) in brands) {
            checkAllPairs(primary, secondary, isDark = false)
        }
    }

    @Test
    fun `dark theme carries the same AAA guarantee`() {
        for ((primary, secondary) in brands) {
            checkAllPairs(primary, secondary, isDark = true)
        }
    }

    @Test
    fun `brand that passes both conditions stays unmodified in dark mode`() {
        val (bg, fg) = ContrastMath.accessibleBrand(Color(0xFFFFC107), darkSurface)
        assertTrue(bg == Color(0xFFFFC107), "brand changed to $bg")
        assertTrue(fg == Color.Black)
        assertTrue(ContrastMath.contrastRatio(fg, bg) >= 7.0)
        assertTrue(ContrastMath.contrastRatio(bg, darkSurface) >= 3.0)
    }

    @Test
    fun `brand too close to the dark surface is lifted instead of kept`() {
        // #1B5E20 passes 7.87:1 with white text, but it is only 2.18:1 from the
        // dark surface: keeping it would hide the button. The rule must lift it
        // and switch to dark text instead.
        val original = Color(0xFF1B5E20)
        assertTrue(ContrastMath.contrastRatio(Color.White, original) >= 7.0)
        assertTrue(ContrastMath.contrastRatio(original, darkSurface) < 3.0)
        val (bg, fg) = ContrastMath.accessibleBrand(original, darkSurface)
        assertTrue(bg != original)
        assertTrue(ContrastMath.contrastRatio(fg, bg) >= 7.0)
        assertTrue(ContrastMath.contrastRatio(bg, darkSurface) >= 3.0)
    }

    @Test
    fun `every hue resolves to an AAA pair in dark mode`() {
        // Sweep the brand space: for every starting color the dark branch must
        // return a pair that passes 7:1 and a background that stays visible.
        var hue = 0
        while (hue < 360) {
            val h = hue / 60f
            val seg = h.toInt()
            val f = h - seg
            val (r, g, b) = when (seg) {
                0 -> Triple(1f, f, 0f)
                1 -> Triple(1f - f, 1f, 0f)
                2 -> Triple(0f, 1f, f)
                3 -> Triple(0f, 1f - f, 1f)
                4 -> Triple(f, 0f, 1f)
                else -> Triple(1f, 0f, 1f - f)
            }
            for (value in listOf(0.25f, 0.45f, 0.65f, 0.85f)) {
                val brand = Color(r * value, g * value, b * value, 1f)
                val (bg, fg) = ContrastMath.accessibleBrand(brand, darkSurface)
                val ratio = ContrastMath.contrastRatio(fg, bg)
                assertTrue(
                    ratio >= 7.0,
                    "hue=$hue value=$value brand=$brand resolved to ($bg,$fg) ratio ${"%.3f".format(ratio)}"
                )
                val boundary = ContrastMath.contrastRatio(bg, darkSurface)
                assertTrue(
                    boundary >= 3.0,
                    "hue=$hue value=$value background $bg only $boundary from the surface"
                )
            }
            hue += 15
        }
    }
}
