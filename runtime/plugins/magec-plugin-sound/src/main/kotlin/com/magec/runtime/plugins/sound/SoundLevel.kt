package com.magec.runtime.plugins.sound

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Microphone level math: RMS/peak/dBFS from PCM16 samples.
 * Pure and JVM-testable (no Android dependencies).
 *
 * Therapy/immersive use: blow to move, breath control, voice-driven play.
 */
object SoundLevel {

    /** Capture format: 16 kHz mono PCM16. */
    const val SAMPLE_RATE = 16000

    /** Silence floor in dBFS (rms == 0 maps here, never −∞). */
    const val DB_FLOOR = -60.0

    data class Level(val rms: Double, val peak: Double, val db: Double)

    /** Analyzes the first [count] samples (normalized 0..1, dBFS floored). */
    fun analyze(samples: ShortArray, count: Int): Level {
        val n = count.coerceIn(0, samples.size)
        if (n == 0) return Level(0.0, 0.0, DB_FLOOR)
        var sumSq = 0.0
        var peak = 0.0
        for (i in 0 until n) {
            val v = samples[i] / 32768.0
            sumSq += v * v
            val abs = kotlin.math.abs(v)
            if (abs > peak) peak = abs
        }
        val rms = sqrt(sumSq / n)
        val db = if (rms <= 0.0) DB_FLOOR else (20.0 * log10(rms)).coerceAtLeast(DB_FLOOR)
        return Level(rms, peak, db)
    }

    /** Flat map for actions/events (`sound.level`). */
    fun asMap(level: Level): Map<String, Any?> = mapOf(
        "rms" to level.rms,
        "peak" to level.peak,
        "db" to level.db,
    )
}
