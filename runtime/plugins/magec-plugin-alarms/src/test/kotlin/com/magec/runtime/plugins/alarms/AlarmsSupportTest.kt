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

    @Test
    fun `date plus time schedules in device zone`() {
        val zone = java.time.ZoneId.systemDefault()
        fun epoch(date: String, time: String): Long =
            java.time.LocalDate.parse(date).atTime(java.time.LocalTime.parse(time))
                .atZone(zone).toInstant().toEpochMilli()

        val triggerAt = AlarmSupport.parseSchedule(
            mapOf("date" to "2024-06-15", "time" to "08:30"),
            now,
        ).getOrThrow()
        assertEquals(epoch("2024-06-15", "08:30"), triggerAt)

        // Sin hora: 09:00. Con segundos: también vale.
        assertEquals(
            epoch("2024-06-15", "09:00"),
            AlarmSupport.parseSchedule(mapOf("date" to "2024-06-15"), now).getOrThrow(),
        )
        assertEquals(
            epoch("2024-06-15", "08:30:45"),
            AlarmSupport.parseSchedule(
                mapOf("date" to "2024-06-15", "time" to "08:30:45"),
                now,
            ).getOrThrow(),
        )
    }

    @Test
    fun `date time has lowest precedence and honest errors`() {
        // Precedencia: inMs > inMinutes > atEpochMs > date+time.
        val explicit = now + 120_000
        assertEquals(
            explicit,
            AlarmSupport.parseSchedule(
                mapOf("atEpochMs" to explicit, "date" to "2024-06-15", "time" to "08:30"),
                now,
            ).getOrThrow(),
        )

        val badDate = AlarmSupport.parseSchedule(mapOf("date" to "15/06/2030"), now)
        assertTrue(badDate.isFailure)
        assertTrue(badDate.exceptionOrNull()!!.message!!.contains("YYYY-MM-DD"))

        val badTime = AlarmSupport.parseSchedule(mapOf("date" to "2024-06-15", "time" to "mañana"), now)
        assertTrue(badTime.isFailure)
        assertTrue(badTime.exceptionOrNull()!!.message!!.contains("HH:MM"))

        val lonelyTime = AlarmSupport.parseSchedule(mapOf("time" to "08:30"), now)
        assertTrue(lonelyTime.isFailure)
        assertTrue(lonelyTime.exceptionOrNull()!!.message!!.contains("sin 'date'"))

        // Fecha pasada: error de pasado, no programación silenciosa.
        val past = AlarmSupport.parseSchedule(mapOf("date" to "2020-01-01", "time" to "08:30"), now)
        assertTrue(past.isFailure)
        assertTrue(past.exceptionOrNull()!!.message!!.contains("pasado"))
    }
}
