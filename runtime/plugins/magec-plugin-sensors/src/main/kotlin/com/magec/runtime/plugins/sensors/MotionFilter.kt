package com.magec.runtime.plugins.sensors

/**
 * Per-axis moving-average filter to stabilize sensor signals.
 *
 * Pure logic (JVM-testable): keeps the last [windowSize] samples and
 * returns the average per axis. A window of 1 means no filter.
 */
class MotionFilter(private val windowSize: Int = 5) {

    init {
        require(windowSize >= 1) { "windowSize must be >= 1, got $windowSize" }
    }

    private val samples = ArrayDeque<List<Float>>()

    /**
     * Adds [values] (one value per axis) and returns the moving average per axis,
     * or null when there are no samples yet (does not happen after adding).
     */
    fun smooth(values: List<Float>): List<Float> {
        require(values.isNotEmpty()) { "MotionFilter needs at least one axis" }
        samples.addLast(values)
        while (samples.size > windowSize) {
            samples.removeFirst()
        }
        val axes = values.size
        val sums = FloatArray(axes)
        for (sample in samples) {
            for (axis in 0 until axes) {
                // Defensivo: muestras de dimensiones distintas no deben romper
                // the filter (e.g. sensor restarted with fewer axes).
                sums[axis] += sample.getOrElse(axis) { 0f }
            }
        }
        return sums.map { it / samples.size }
    }

    fun reset() {
        samples.clear()
    }
}
