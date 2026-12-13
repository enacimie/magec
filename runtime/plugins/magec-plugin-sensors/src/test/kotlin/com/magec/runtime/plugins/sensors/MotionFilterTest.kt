package com.magec.runtime.plugins.sensors

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class MotionFilterTest {

    @Test
    fun `window of one returns the raw sample`() {
        val filter = MotionFilter(1)
        assertEquals(listOf(3f, 4f, 5f), filter.smooth(listOf(3f, 4f, 5f)))
        assertEquals(listOf(7f, 8f, 9f), filter.smooth(listOf(7f, 8f, 9f)))
    }

    @Test
    fun `averages over the window`() {
        val filter = MotionFilter(3)
        filter.smooth(listOf(0f))
        filter.smooth(listOf(3f))
        val result = filter.smooth(listOf(6f))
        assertEquals(3f, result[0])
    }

    @Test
    fun `drops oldest samples once window is full`() {
        val filter = MotionFilter(2)
        filter.smooth(listOf(0f))
        filter.smooth(listOf(10f))
        val result = filter.smooth(listOf(20f)) // window: 10 and 20
        assertEquals(15f, result[0])
    }

    @Test
    fun `smooths each axis independently`() {
        val filter = MotionFilter(2)
        filter.smooth(listOf(0f, 10f, 20f))
        val result = filter.smooth(listOf(2f, 12f, 22f))
        assertEquals(listOf(1f, 11f, 21f), result)
    }

    @Test
    fun `reset clears history`() {
        val filter = MotionFilter(3)
        filter.smooth(listOf(100f))
        filter.reset()
        assertEquals(listOf(5f), filter.smooth(listOf(5f)))
    }

    @Test
    fun `rejects invalid window`() {
        assertThrows(IllegalArgumentException::class.java) { MotionFilter(0) }
    }

    @Test
    fun `short samples do not break the filter`() {
        val filter = MotionFilter(3)
        filter.smooth(listOf(1f, 2f, 3f))
        val result = filter.smooth(listOf(4f)) // sample with fewer axes
        assertEquals(1, result.size)
        assertEquals((1f + 4f) / 2f, result[0])
    }
}
