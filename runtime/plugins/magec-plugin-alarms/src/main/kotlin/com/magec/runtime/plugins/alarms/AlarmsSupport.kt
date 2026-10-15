package com.magec.runtime.plugins.alarms

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Recordatorio programado. */
@Serializable
data class AlarmRecord(
    val id: String,
    /** Instante de disparo en epoch millis (RTC). */
    val triggerAt: Long,
    val title: String,
    val body: String = "",
)

/** Serialización del almacén de recordatorios (JSON en SharedPreferences). */
object AlarmsCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(records: List<AlarmRecord>): String = json.encodeToString(records)

    fun decode(raw: String?): List<AlarmRecord> =
        if (raw.isNullOrBlank()) emptyList() else json.decodeFromString(raw)
}

/** Cálculo del instante de disparo. Puro (JVM-testable). */
object AlarmSupport {

    /** Margen mínimo: programar para "ahora mismo" no es un recordatorio. */
    const val MIN_LEAD_MS = 1_000L

    /** Un año; más allá casi siempre es un error de unidades (ms vs s). */
    const val MAX_FUTURE_MS = 366L * 24 * 60 * 60 * 1000

    /**
     * Lee `inMs`, `inMinutes`, `atEpochMs` o el par `date`+`time` de los
     * params y devuelve el instante de disparo, con errores legibles cuando
     * falta o no es válido. `date` es `YYYY-MM-DD` (formato de los campos
     * `date` de Magec) y `time` es `HH:MM` en 24 h (formato de los campos
     * `time`); sin `time` se programa a las 09:00. La zona horaria es la
     * del dispositivo. Precedencia: inMs > inMinutes > atEpochMs >
     * date+time.
     */
    fun parseSchedule(params: Map<String, Any?>, now: Long): Result<Long> {
        val inMs = longParam(params, "inMs")
        val inMinutes = doubleParam(params, "inMinutes")
        val atEpochMs = longParam(params, "atEpochMs")
        val date = stringParam(params, "date")
        val time = stringParam(params, "time")

        val triggerAt = when {
            inMs != null -> now + inMs
            inMinutes != null -> now + (inMinutes * 60_000).toLong()
            atEpochMs != null -> atEpochMs
            date != null -> return parseDateTime(date, time).fold(
                onSuccess = { instant -> checkBounds(instant, now) },
                onFailure = { Result.failure(it) },
            )
            time != null -> return Result.failure(
                IllegalArgumentException(
                    "alarms.schedule: 'time' sin 'date' no programa nada"
                )
            )
            else -> return Result.failure(
                IllegalArgumentException(
                    "alarms.schedule requires 'inMs', 'inMinutes', 'atEpochMs' or 'date' (+ 'time')"
                )
            )
        }

        return checkBounds(triggerAt, now)
    }

    /**
     * Combina `date` (`YYYY-MM-DD`) y `time` (`HH:MM` 24 h, 09:00 por
     * defecto) en epoch millis en la zona del dispositivo.
     */
    fun parseDateTime(date: String, time: String?): Result<Long> {
        val localDate = runCatching {
            LocalDate.parse(date.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
        }.getOrNull() ?: return Result.failure(
            IllegalArgumentException(
                "alarms.schedule: 'date' debe ser YYYY-MM-DD (p. ej. 2026-12-25), recibido: '$date'"
            )
        )
        val localTime = if (time.isNullOrBlank()) {
            LocalTime.of(9, 0)
        } else {
            val raw = time.trim()
            runCatching {
                if (raw.count { it == ':' } == 1) {
                    LocalTime.parse(raw, DateTimeFormatter.ofPattern("H:mm"))
                } else {
                    LocalTime.parse(raw, DateTimeFormatter.ISO_LOCAL_TIME)
                }
            }.getOrNull() ?: return Result.failure(
                IllegalArgumentException(
                    "alarms.schedule: 'time' debe ser HH:MM en 24 h (p. ej. 08:30), recibido: '$time'"
                )
            )
        }
        return Result.success(
            localDate.atTime(localTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        )
    }

    private fun checkBounds(triggerAt: Long, now: Long): Result<Long> {
        if (triggerAt < now + MIN_LEAD_MS) {
            return Result.failure(
                IllegalArgumentException(
                    "alarms.schedule: el instante ya está en el pasado (${formatWhen(triggerAt, now)})"
                )
            )
        }
        if (triggerAt > now + MAX_FUTURE_MS) {
            return Result.failure(
                IllegalArgumentException(
                    "alarms.schedule: más de un año en el futuro; ¿unidades equivocadas (ms vs s)?"
                )
            )
        }
        return Result.success(triggerAt)
    }

    /** "en 45 s", "en 10 min", "en 3 h", "en 2 días", "ya vencido". */
    fun formatWhen(triggerAt: Long, now: Long): String {
        val delta = triggerAt - now
        return when {
            delta < 0 -> "ya vencido"
            delta < 60_000 -> "en ${delta / 1000} s"
            delta < 3_600_000 -> "en ${delta / 60_000} min"
            delta < 48 * 3_600_000 -> "en ${delta / 3_600_000} h"
            else -> "en ${delta / (24 * 3_600_000)} días"
        }
    }

    /** Id corto y único para un recordatorio. */
    fun newId(): String = java.util.UUID.randomUUID().toString().substring(0, 8)

    private fun stringParam(params: Map<String, Any?>, key: String): String? =
        params[key]?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    private fun longParam(params: Map<String, Any?>, key: String): Long? =
        when (val value = params[key]) {
            is Number -> value.toLong()
            is String -> value.trim().toLongOrNull()
            else -> null
        }

    private fun doubleParam(params: Map<String, Any?>, key: String): Double? =
        when (val value = params[key]) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        }
}

/** Configuración del plugin alarms declarada en app.yaml. */
data class AlarmsConfig(
    val channelName: String = "Recordatorios",
    val defaultMinutes: Double? = null,
) {
    companion object {
        fun from(config: Map<String, String>): AlarmsConfig = AlarmsConfig(
            channelName = config["channelName"]?.trim()?.takeIf { it.isNotEmpty() } ?: "Recordatorios",
            defaultMinutes = config["defaultMinutes"]?.trim()?.toDoubleOrNull()?.takeIf { it > 0 },
        )
    }
}
