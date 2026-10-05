package com.magec.runtime.plugins.canvas

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DrawingStateTest {

    private fun state() = DrawingState()

    @Test
    fun `starts empty with black color and default width`() {
        val state = state()
        assertTrue(state.isEmpty())
        assertEquals(0xFF000000.toInt(), state.colorArgb.value)
        assertEquals(6f, state.widthPx.value)
    }

    @Test
    fun `begin and end creates a stroke`() {
        val state = state()
        state.beginStroke(0f, 0f)
        state.extendStroke(10f, 10f)
        state.extendStroke(20f, 20f)
        state.endStroke()

        assertEquals(1, state.strokes.value.size)
        val stroke = state.strokes.value.first()
        assertEquals(3, stroke.points.size)
        assertEquals(StrokePoint(20f, 20f), stroke.points.last())
        assertNull(state.currentStroke.value)
    }

    @Test
    fun `single point stroke is discarded`() {
        val state = state()
        state.beginStroke(5f, 5f)
        state.endStroke()
        assertTrue(state.strokes.value.isEmpty())
    }

    @Test
    fun `extend without begin auto-starts a stroke`() {
        val state = state()
        state.extendStroke(1f, 2f)
        state.extendStroke(3f, 4f)
        state.endStroke()
        val stroke = state.strokes.value.single()
        assertEquals(StrokePoint(1f, 2f), stroke.points.first())
        assertEquals(StrokePoint(3f, 4f), stroke.points.last())
    }

    @Test
    fun `stroke captures color and width at start`() {
        val state = state()
        state.setColor(0xFFD32F2F.toInt())
        state.setWidth(20f)
        state.beginStroke(0f, 0f)
        state.extendStroke(1f, 1f)
        state.endStroke()

        val stroke = state.strokes.value.single()
        assertEquals(0xFFD32F2F.toInt(), stroke.colorArgb)
        assertEquals(20f, stroke.widthPx)
    }

    @Test
    fun `undo removes last stroke and reports emptiness`() {
        val state = state()
        state.beginStroke(0f, 0f); state.extendStroke(1f, 1f); state.endStroke()
        state.beginStroke(2f, 2f); state.extendStroke(3f, 3f); state.endStroke()
        assertEquals(2, state.strokes.value.size)

        assertTrue(state.undo())
        assertEquals(1, state.strokes.value.size)
        assertTrue(state.undo())
        assertFalse(state.undo())
        assertTrue(state.strokes.value.isEmpty())
    }

    @Test
    fun `clear removes everything`() {
        val state = state()
        state.beginStroke(0f, 0f); state.extendStroke(1f, 1f); state.endStroke()
        state.clear()
        assertTrue(state.strokes.value.isEmpty())
        assertNull(state.currentStroke.value)
        assertTrue(state.isEmpty())
    }

    @Test
    fun `viewport requires positive dimensions`() {
        val state = state()
        state.setViewport(0, 100)
        assertNull(state.viewport.value)
        state.setViewport(320, 480)
        assertEquals(320 to 480, state.viewport.value)
    }

    @Test
    fun `width must be positive`() {
        val state = state()
        assertThrows(IllegalArgumentException::class.java) { state.setWidth(0f) }
    }
}

class CanvasColorsTest {

    @Test
    fun `parses six digit hex as opaque`() {
        assertEquals(0xFF1976D2.toInt(), CanvasColors.parseArgb("#1976D2"))
        assertEquals(0xFF1976D2.toInt(), CanvasColors.parseArgb("1976D2"))
    }

    @Test
    fun `parses eight digit hex with alpha`() {
        assertEquals(0x801976D2.toInt(), CanvasColors.parseArgb("#801976D2"))
    }

    @Test
    fun `rejects invalid values`() {
        assertNull(CanvasColors.parseArgb(null))
        assertNull(CanvasColors.parseArgb(""))
        assertNull(CanvasColors.parseArgb("#12345"))
        assertNull(CanvasColors.parseArgb("#GGGGGG"))
        assertNull(CanvasColors.parseArgb("#123456789"))
    }

    @Test
    fun `formats argb`() {
        assertEquals("#FF1976D2", CanvasColors.formatArgb(0xFF1976D2.toInt()))
    }

    @Test
    fun `palette has distinct colors`() {
        assertEquals(CanvasColors.palette.size, CanvasColors.palette.distinct().size)
        assertTrue(CanvasColors.palette.size >= 6)
    }
}
