package com.magec.runtime.plugins.sensors

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShakeDetectorTest {

    @Test
    fun `rest gravity never fires`() {
        val detector = ShakeDetector()
        repeat(50) {
            assertNull(detector.sample(0.1f, 0.2f, 9.81f, it * 20L))
        }
    }

    @Test
    fun `sharp acceleration fires once per debounce window`() {
        val detector = ShakeDetector(thresholdMs2 = 12f, debounceMs = 800L)
        val strength = detector.sample(25f, 0f, 0f, 1000L)
        assertTrue((strength ?: 0f) > 0f)
        assertNull(detector.sample(25f, 0f, 0f, 1200L), "debounced")
        assertTrue(detector.sample(25f, 0f, 0f, 2000L) != null, "fires again after debounce")
    }

    @Test
    fun `weak movement stays silent`() {
        val detector = ShakeDetector(thresholdMs2 = 12f, debounceMs = 800L)
        assertNull(detector.sample(3f, 4f, 9.81f, 1000L))
    }

    @Test
    fun `non-finite samples are ignored`() {
        val detector = ShakeDetector()
        assertNull(detector.sample(Float.NaN, 0f, 9.81f, 1000L))
    }

    @Test
    fun `reset re-arms immediately`() {
        val detector = ShakeDetector(thresholdMs2 = 12f, debounceMs = 60_000L)
        detector.sample(25f, 0f, 0f, 1000L)
        assertNull(detector.sample(25f, 0f, 0f, 1100L))
        detector.reset()
        assertTrue(detector.sample(25f, 0f, 0f, 1200L) != null)
    }

    @Test
    fun `shake config clamps to sane ranges`() {
        assertEquals(12f, SensorConfig.shakeThresholdFor(null))
        assertEquals(2f, SensorConfig.shakeThresholdFor("0.5"))
        assertEquals(30f, SensorConfig.shakeThresholdFor("99"))
        assertEquals(800L, SensorConfig.shakeDebounceFor(null))
        assertEquals(200L, SensorConfig.shakeDebounceFor("10"))
        assertEquals(5000L, SensorConfig.shakeDebounceFor("99999"))
    }
}
