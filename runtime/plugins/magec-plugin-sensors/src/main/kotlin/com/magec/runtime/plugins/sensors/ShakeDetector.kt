package com.magec.runtime.plugins.sensors

import kotlin.math.sqrt

/**
 * Shake detector on raw accelerometer samples: fires when the acceleration
 * magnitude departs from gravity by more than [thresholdMs2], at most once
 * per [debounceMs]. Pure and JVM-testable (no Android dependencies).
 *
 * Therapy/immersive use: shake to roll, to wake, to confirm with a gesture.
 */
class ShakeDetector(
    private val thresholdMs2: Float = 12f,
    private val debounceMs: Long = 800L,
) {
    private var lastFireMs: Long = Long.MIN_VALUE

    /**
     * Feeds one raw sample (m/s²). Returns the shake strength
     * (|magnitude − g|) when a shake starts, null otherwise.
     */
    fun sample(ax: Float, ay: Float, az: Float, nowMs: Long): Float? {
        if (!ax.isFinite() || !ay.isFinite() || !az.isFinite()) return null
        val magnitude = sqrt(ax * ax + ay * ay + az * az)
        val strength = kotlin.math.abs(magnitude - 9.81f)
        if (strength < thresholdMs2) return null
        if (lastFireMs != Long.MIN_VALUE && nowMs - lastFireMs < debounceMs) return null
        lastFireMs = nowMs
        return strength
    }

    fun reset() {
        lastFireMs = Long.MIN_VALUE
    }
}
