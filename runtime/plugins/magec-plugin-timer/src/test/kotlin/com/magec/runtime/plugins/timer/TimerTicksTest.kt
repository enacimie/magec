package com.magec.runtime.plugins.timer

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TimerTicksTest {

    @Test
    fun `emits epoch millis at the given pace`() = runBlocking {
        val ticks = withTimeout(2000) {
            TimerTicks.flow(intervalMs = 10).take(3).toList()
        }
        assertEquals(3, ticks.size)
        val t0 = ticks[0]["t"] as Long
        val t1 = ticks[1]["t"] as Long
        assertTrue(t1 >= t0, "monotonic, got $ticks")
        assertTrue(t0 > 1_700_000_000_000L, "epoch millis, got $t0")
    }

    @Test
    fun `non-positive interval fails fast`() {
        var failed = false
        runBlocking {
            try {
                TimerTicks.flow(intervalMs = 0).take(1).toList()
            } catch (e: IllegalArgumentException) {
                failed = true
            }
        }
        assertTrue(failed)
    }
}
