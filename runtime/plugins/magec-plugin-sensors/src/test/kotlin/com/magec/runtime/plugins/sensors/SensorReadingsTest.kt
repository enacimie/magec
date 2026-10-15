package com.magec.runtime.plugins.sensors

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SensorReadingsTest {

    @Test
    fun `axis formats each component`() {
        assertEquals("1.00 / -2.50 / 0.00", SensorFormat.axis(listOf(1f, -2.5f, 0f)))
    }

    @Test
    fun `axis uses em dash when no data`() {
        assertEquals("—", SensorFormat.axis(null))
    }

    @Test
    fun `single value formats with unit`() {
        assertEquals("12.0 lx", SensorFormat.single(12f, decimals = 1, unit = " lx"))
        assertEquals("—", SensorFormat.single(null))
    }

    @Test
    fun `steps formats or dash`() {
        assertEquals("1234", SensorFormat.steps(1234))
        assertEquals("—", SensorFormat.steps(null))
    }

    @Test
    fun `action map exposes flat keys`() {
        val snapshot = SensorSnapshot(
            accelerometer = listOf(1f, 2f, 3f),
            magneticField = listOf(4f, 5f, 6f),
            orientation = listOf(90f, 10f, -5f),
            light = 42f,
            steps = 7,
            proximity = 5f,
            pressure = 1013f,
            humidity = 55f,
            temperature = 21.5f,
        )
        val map = SensorFormat.asActionMap(snapshot)
        assertEquals(1f, map["accelerometerX"])
        assertEquals(3f, map["accelerometerZ"])
        assertEquals(5f, map["magneticY"])
        assertEquals(90f, map["azimuth"])
        assertEquals(42f, map["light"])
        assertEquals(7, map["steps"])
        assertEquals(5f, map["proximity"])
        assertEquals(1013f, map["pressure"])
        assertEquals(55f, map["humidity"])
        assertEquals(21.5f, map["temperature"])
        assertEquals(null, map["gyroscopeX"])
    }

    @Test
    fun `config maps rate names to sensor delays`() {
        assertEquals(1, SensorConfig.delayFor("game"))
        assertEquals(1, SensorConfig.delayFor(null))
        assertEquals(2, SensorConfig.delayFor("ui"))
        assertEquals(3, SensorConfig.delayFor("normal"))
        assertEquals(0, SensorConfig.delayFor("fastest"))
        assertEquals(1, SensorConfig.delayFor("desconocido"))
    }

    @Test
    fun `config clamps smoothing window`() {
        assertEquals(5, SensorConfig.smoothingFor(null))
        assertEquals(1, SensorConfig.smoothingFor("0"))
        assertEquals(50, SensorConfig.smoothingFor("999"))
        assertEquals(10, SensorConfig.smoothingFor("10"))
    }

    @Test
    fun `config from strings combines both`() {
        val config = SensorConfig.from(rate = "ui", smoothing = "3")
        assertEquals(2, config.delayMicros)
        assertEquals(3, config.smoothingWindow)
        assertTrue(config.smoothingWindow in 1..50)
    }
}
