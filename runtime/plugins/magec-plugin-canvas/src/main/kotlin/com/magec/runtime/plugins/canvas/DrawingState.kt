package com.magec.runtime.plugins.canvas

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StrokePoint(val x: Float, val y: Float)

data class Stroke(
    val points: List<StrokePoint>,
    val colorArgb: Int,
    val widthPx: Float,
)

/**
 * Canvas state: strokes, current color and thickness.
 *
 * Pure logic (no Android) so it is testable on the JVM: the screen only
 * paints [strokes] + [currentStroke] and feeds the pointer events.
 */
class DrawingState {

    private val _strokes = MutableStateFlow<List<Stroke>>(emptyList())
    val strokes: StateFlow<List<Stroke>> = _strokes.asStateFlow()

    private val _currentStroke = MutableStateFlow<Stroke?>(null)
    val currentStroke: StateFlow<Stroke?> = _currentStroke.asStateFlow()

    private val _colorArgb = MutableStateFlow(0xFF000000.toInt())
    val colorArgb: StateFlow<Int> = _colorArgb.asStateFlow()

    private val _widthPx = MutableStateFlow(6f)
    val widthPx: StateFlow<Float> = _widthPx.asStateFlow()

    /** Canvas size in pixels; the screen fixes it when measured. */
    private val _viewport = MutableStateFlow<Pair<Int, Int>?>(null)
    val viewport: StateFlow<Pair<Int, Int>?> = _viewport.asStateFlow()

    private var drawing = false
    private val currentPoints = mutableListOf<StrokePoint>()

    fun setViewport(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            _viewport.value = width to height
        }
    }

    fun setColor(argb: Int) {
        _colorArgb.value = argb
    }

    fun setWidth(px: Float) {
        require(px > 0f) { "Stroke width must be > 0, got $px" }
        _widthPx.value = px
    }

    fun beginStroke(x: Float, y: Float) {
        currentPoints.clear()
        currentPoints.add(StrokePoint(x, y))
        drawing = true
        _currentStroke.value = Stroke(currentPoints.toList(), _colorArgb.value, _widthPx.value)
    }

    fun extendStroke(x: Float, y: Float) {
        if (!drawing) {
            beginStroke(x, y)
            return
        }
        currentPoints.add(StrokePoint(x, y))
        _currentStroke.value = Stroke(currentPoints.toList(), _colorArgb.value, _widthPx.value)
    }

    fun endStroke() {
        val stroke = _currentStroke.value
        if (drawing && stroke != null && stroke.points.size > 1) {
            _strokes.value = _strokes.value + stroke
        }
        currentPoints.clear()
        drawing = false
        _currentStroke.value = null
    }

    /** true when there is no finished or in-progress stroke (empty canvas). */
    fun isEmpty(): Boolean = _strokes.value.isEmpty() && _currentStroke.value == null

    /** true when there was something to undo. */
    fun undo(): Boolean {
        val current = _strokes.value
        if (current.isEmpty()) return false
        _strokes.value = current.dropLast(1)
        return true
    }

    fun clear() {
        _strokes.value = emptyList()
        currentPoints.clear()
        drawing = false
        _currentStroke.value = null
    }
}
