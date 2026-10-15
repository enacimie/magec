package com.magec.runtime.plugins.sound

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.sqrt

class SoundLevelTest {

    @Test
    fun `silence maps to zero and floor db`() {
        val level = SoundLevel.analyze(ShortArray(160), 160)
        assertEquals(0.0, level.rms)
        assertEquals(0.0, level.peak)
        assertEquals(SoundLevel.DB_FLOOR, level.db)
    }

    @Test
    fun `empty input is silence`() {
        val level = SoundLevel.analyze(ShortArray(0), 0)
        assertEquals(SoundLevel.DB_FLOOR, level.db)
    }

    @Test
    fun `full-scale dc measures 0 dbfs`() {
        val level = SoundLevel.analyze(ShortArray(100) { 32767 }, 100)
        assertEquals(1.0, level.rms, 1e-4)
        assertEquals(1.0, level.peak, 1e-4)
        assertEquals(0.0, level.db, 0.01)
    }

    @Test
    fun `half amplitude is minus 6 db`() {
        val level = SoundLevel.analyze(ShortArray(100) { 16384 }, 100)
        assertEquals(0.5, level.rms, 1e-4)
        assertEquals(-6.02, level.db, 0.05)
    }

    @Test
    fun `rms follows the signal energy`() {
        // Alternating full-scale/zero: rms = 1/sqrt(2).
        val samples = ShortArray(100) { if (it % 2 == 0) 32767 else 0 }
        val level = SoundLevel.analyze(samples, 100)
        assertEquals(1.0 / sqrt(2.0), level.rms, 1e-4)
        assertEquals(1.0, level.peak, 1e-4)
    }

    @Test
    fun `count bounds the analyzed window`() {
        val samples = ShortArray(100) { 32767 }
        val level = SoundLevel.analyze(samples, 50)
        assertEquals(1.0, level.rms, 1e-4)
        val none = SoundLevel.analyze(samples, -5)
        assertEquals(SoundLevel.DB_FLOOR, none.db)
    }

    @Test
    fun `asMap exposes rms peak db`() {
        val map = SoundLevel.asMap(SoundLevel.Level(0.5, 0.8, -6.0))
        assertEquals(0.5, map["rms"])
        assertEquals(0.8, map["peak"])
        assertEquals(-6.0, map["db"])
    }
}
