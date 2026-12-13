package com.magec.runtime.plugins.palette

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PaletteColorsTest {

    @Test
    fun `normalize accepts 6 and 8 digit hex uppercasing it`() {
        assertEquals("#FF0000", PaletteColors.normalize("#ff0000"))
        assertEquals("#AABBCC", PaletteColors.normalize("  #aabbcc  "))
        assertEquals("#80FF0000", PaletteColors.normalize("#80ff0000"))
    }

    @Test
    fun `normalize rejects anything that is not hex`() {
        assertEquals(null, PaletteColors.normalize(null))
        assertEquals(null, PaletteColors.normalize(""))
        assertEquals(null, PaletteColors.normalize("red"))
        assertEquals(null, PaletteColors.normalize("#FFF"))
        assertEquals(null, PaletteColors.normalize("#GGGGGG"))
        assertEquals(null, PaletteColors.normalize("FF0000"))
        assertEquals(null, PaletteColors.normalize("#FF00000"))
    }

    @Test
    fun `parse keeps valid entries normalized deduplicated and ordered`() {
        assertEquals(
            listOf("#FF0000", "#00FF00", "#0000FF"),
            PaletteColors.parse("#ff0000, #00FF00,#0000ff , #FF0000"),
        )
        assertTrue(PaletteColors.parse(null).isEmpty())
        assertTrue(PaletteColors.parse("").isEmpty())
        assertTrue(PaletteColors.parse("red, blue").isEmpty())
    }

    @Test
    fun `invalid lists the entries to report`() {
        assertEquals(
            listOf("red", "#FFF"),
            PaletteColors.invalid("#ff0000, red, #FFF"),
        )
        assertTrue(PaletteColors.invalid(null).isEmpty())
        assertTrue(PaletteColors.invalid("#AABBCC").isEmpty())
    }

    @Test
    fun `columns clamps to 1-6 defaulting to 4`() {
        assertEquals(4, PaletteColors.columns(null))
        assertEquals(4, PaletteColors.columns(""))
        assertEquals(4, PaletteColors.columns("muchas"))
        assertEquals(2, PaletteColors.columns("2"))
        assertEquals(1, PaletteColors.columns("0"))
        assertEquals(6, PaletteColors.columns("99"))
    }

    @Test
    fun `defaults are all valid and unique`() {
        assertTrue(PaletteColors.DEFAULTS.isNotEmpty())
        assertEquals(PaletteColors.DEFAULTS.size, PaletteColors.DEFAULTS.toSet().size)
        assertTrue(PaletteColors.DEFAULTS.all { PaletteColors.normalize(it) != null })
    }

    @Test
    fun `toColor interprets hex as argb, not raw packed bits`() {
        // Regression (T28, device 2026-12-12): Color(toULong(16)) fell to the
        // constructor de valor EMPAQUETADO de Compose; los bits de color space
        // came out garbage and the swatch's first draw blew up with
        // ArrayIndexOutOfBoundsException en getColorSpace.
        val red = PaletteColors.toColor("#F44336")
        assertEquals(0xF4 / 255f, red.red, 1e-4f)
        assertEquals(0x43 / 255f, red.green, 1e-4f)
        assertEquals(0x36 / 255f, red.blue, 1e-4f)
        assertEquals(1f, red.alpha, 1e-4f)
        val withAlpha = PaletteColors.toColor("#80FF0000")
        assertEquals(0x80 / 255f, withAlpha.alpha, 1e-4f)
        assertEquals(1f, withAlpha.red, 1e-4f)
        PaletteColors.DEFAULTS.forEach { PaletteColors.toColor(it) }
    }
}
