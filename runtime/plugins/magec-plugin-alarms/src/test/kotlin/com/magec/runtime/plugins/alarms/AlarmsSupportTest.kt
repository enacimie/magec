package com.magec.runtime.plugins.alarms

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AlarmsSupportTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `schedule accepts relative and absolute instants`() {
        assertEquals(now + 5_000, AlarmSupport.parseSchedule(mapOf("inMs" to "5000"), now).getOrThrow())
        assertEquals(now + 600_000, AlarmSupport.parseSchedule(mapOf("inMinutes" to 10), now).getOrThrow())
        assertEquals(now + 90_000, AlarmSupport.parseSchedule(mapOf("inMinutes" to "1.5"), now).getOrThrow())
        assertEquals(now + 30_000, AlarmSupport.parseSchedule(mapOf("atEpochMs" to (now + 30_000)), now).getOrThrow())
        // Precedencia: inMs > inMinutes > atEpochMs.
        assertEquals(
            now + 2_000,
            AlarmSupport.parseSchedule(
                mapOf("inMs" to 2_000, "inMinutes" to 10, "atEpochMs" to now + 99_999),
                now,
            ).getOrThrow(),
        )
    }

    @Test
    fun `missing or unusable schedule parameters fail with guidance`() {
        val missing = AlarmSupport.parseSchedule(emptyMap(), now)
        assertTrue(missing.isFailure)
        assertTrue(missing.exceptionOrNull()!!.message!!.contains("inMs"))

        val garbage = AlarmSupport.parseSchedule(mapOf("inMinutes" to "pronto"), now)
        assertTrue(garbage.isFailure)
    }

    @Test
    fun `past and absurdly distant instants are rejected`() {
        val past = AlarmSupport.parseSchedule(mapOf("inMs" to -10_000), now)
        assertTrue(past.isFailure)
        assertTrue(past.exceptionOrNull()!!.message!!.contains("pasado"))

        val nowish = AlarmSupport.parseSchedule(mapOf("inMs" to 10), now)
        assertTrue(nowish.isFailure, "menos de 1 s de margen no es un recordatorio")

        val tooFar = AlarmSupport.parseSchedule(mapOf("inMinutes" to 367L * 24 * 60), now)
        assertTrue(tooFar.isFailure)
        assertTrue(tooFar.exceptionOrNull()!!.message!!.contains("unidades"))
    }

    @Test
    fun `when formatting picks a human unit`() {
        assertEquals("ya vencido", AlarmSupport.formatWhen(now - 1, now))
        assertEquals("en 45 s", AlarmSupport.formatWhen(now + 45_000, now))
        assertEquals("en 1 min", AlarmSupport.formatWhen(now + 61_000, now))
        assertEquals("en 3 h", AlarmSupport.formatWhen(now + 3 * 3_600_000, now))
        assertEquals("en 2 días", AlarmSupport.formatWhen(now + 2 * 24 * 3_600_000, now))
    }

    @Test
    fun `ids are short and unique`() {
        val first = AlarmSupport.newId()
        val second = AlarmSupport.newId()
        assertEquals(8, first.length)
        assertNotEquals(first, second)
    }

    @Test
    fun `codec round-trips records and tolerates blanks`() {
        val records = listOf(
            AlarmRecord(id = "a1", triggerAt = now, title = "Medicina", body = "2 pastillas"),
            AlarmRecord(id = "b2", triggerAt = now + 60_000, title = "Llamar"),
        )
        val encoded = AlarmsCodec.encode(records)
        assertEquals(records, AlarmsCodec.decode(encoded))
        assertEquals(emptyList<AlarmRecord>(), AlarmsCodec.decode(null))
        assertEquals(emptyList<AlarmRecord>(), AlarmsCodec.decode("  "))
    }

    @Test
    fun `config parses channel name and default minutes`() {
        assertEquals(AlarmsConfig(), AlarmsConfig.from(emptyMap()))
        assertEquals(
            AlarmsConfig(channelName = "Mis avisos", defaultMinutes = 10.0),
            AlarmsConfig.from(mapOf("channelName" to " Mis avisos ", "defaultMinutes" to "10")),
        )
        assertEquals(AlarmsConfig(), AlarmsConfig.from(mapOf("defaultMinutes" to "-3", "channelName" to "  ")))
    }
}
