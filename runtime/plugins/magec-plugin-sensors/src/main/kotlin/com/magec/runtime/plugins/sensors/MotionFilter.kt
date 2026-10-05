package com.magec.runtime.plugins.sensors

/**
 * Filtro de media móvil por eje para estabilizar señales de sensores.
 *
 * Lógica pura (JVM-testable): mantiene las últimas [windowSize] muestras y
 * devuelve la media por eje. Una ventana de 1 equivale a sin filtro.
 */
class MotionFilter(private val windowSize: Int = 5) {

    init {
        require(windowSize >= 1) { "windowSize must be >= 1, got $windowSize" }
    }

    private val samples = ArrayDeque<List<Float>>()

    /**
     * Añade [values] (un valor por eje) y devuelve la media móvil por eje,
     * o null si aún no hay muestras (no ocurre tras añadir).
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
                // el filtro (p. ej. sensor reiniciado con menos ejes).
                sums[axis] += sample.getOrElse(axis) { 0f }
            }
        }
        return sums.map { it / samples.size }
    }

    fun reset() {
        samples.clear()
    }
}
