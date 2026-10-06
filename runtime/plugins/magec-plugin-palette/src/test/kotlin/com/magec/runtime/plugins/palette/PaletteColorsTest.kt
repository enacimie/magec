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
}
