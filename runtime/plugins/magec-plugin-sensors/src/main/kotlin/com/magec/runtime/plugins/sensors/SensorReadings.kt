package com.magec.runtime.plugins.sensors

import java.util.Locale

/**
 * Instantánea de los sensores observados. Listas (no FloatArray) para que el
 * estado sea comparable y testable sin Android.
 */
data class SensorSnapshot(
    val accelerometer: List<Float>? = null,
    val gyroscope: List<Float>? = null,
    val magneticField: List<Float>? = null,
    val light: Float? = null,
    val steps: Int? = null,
    /** azimuth, pitch, roll en grados (de accelerometer + magneticField). */
    val orientation: List<Float>? = null,
    /** Environmental inputs for immersive apps (null when the device lacks them). */
    val proximity: Float? = null,
    val pressure: Float? = null,
    val humidity: Float? = null,
    val temperature: Float? = null,
)

/**
 * Formateo de lecturas para UI y acciones. Puro y testable.
 *
 * Formato numérico fijo (Locale.US): los valores de sensores son técnicos y
 * deben ser estables entre dispositivos/idiomas (la UI los etiqueta aparte).
 */
object SensorFormat {

    fun axis(values: List<Float>?, decimals: Int = 2): String =
        values?.joinToString(" / ") { "%.${decimals}f".format(Locale.US, it) } ?: "—"

    fun single(value: Float?, decimals: Int = 1, unit: String = ""): String =
        value?.let { "%.${decimals}f".format(Locale.US, it) + unit } ?: "—"

    fun steps(value: Int?): String = value?.toString() ?: "—"

    /** Mapa plano para acciones (`sensors.read`). */
    fun asActionMap(snapshot: SensorSnapshot): Map<String, Any?> = mapOf(
        "accelerometerX" to snapshot.accelerometer?.getOrNull(0),
        "accelerometerY" to snapshot.accelerometer?.getOrNull(1),
        "accelerometerZ" to snapshot.accelerometer?.getOrNull(2),
        "gyroscopeX" to snapshot.gyroscope?.getOrNull(0),
        "gyroscopeY" to snapshot.gyroscope?.getOrNull(1),
        "gyroscopeZ" to snapshot.gyroscope?.getOrNull(2),
        "magneticX" to snapshot.magneticField?.getOrNull(0),
        "magneticY" to snapshot.magneticField?.getOrNull(1),
        "magneticZ" to snapshot.magneticField?.getOrNull(2),
        "azimuth" to snapshot.orientation?.getOrNull(0),
        "pitch" to snapshot.orientation?.getOrNull(1),
        "roll" to snapshot.orientation?.getOrNull(2),
        "light" to snapshot.light,
        "steps" to snapshot.steps,
        "proximity" to snapshot.proximity,
        "pressure" to snapshot.pressure,
        "humidity" to snapshot.humidity,
        "temperature" to snapshot.temperature,
    )
}

/**
 * Configuración de muestreo validada.
 */
data class SensorConfig(
    val delayMicros: Int,
    val smoothingWindow: Int,
    /** Shake strength threshold in m/s² above gravity (2..30). */
    val shakeThreshold: Float = 12f,
    /** Minimum ms between shake events (200..5000). */
    val shakeDebounceMs: Long = 800L,
) {
    companion object {
        /** Mapea `rate:` de app.yaml a la constante de SensorManager. */
        fun delayFor(rate: String?): Int = when (rate?.trim()?.lowercase()) {
            "ui" -> android.hardware.SensorManager.SENSOR_DELAY_UI
            "normal" -> android.hardware.SensorManager.SENSOR_DELAY_NORMAL
            "fastest" -> android.hardware.SensorManager.SENSOR_DELAY_FASTEST
            "game", null, "" -> android.hardware.SensorManager.SENSOR_DELAY_GAME
            else -> android.hardware.SensorManager.SENSOR_DELAY_GAME
        }

        fun smoothingFor(raw: String?): Int =
            (raw?.trim()?.toIntOrNull() ?: 5).coerceIn(1, 50)

        fun shakeThresholdFor(raw: String?): Float =
            (raw?.trim()?.toFloatOrNull() ?: 12f).coerceIn(2f, 30f)

        fun shakeDebounceFor(raw: String?): Long =
            (raw?.trim()?.toLongOrNull() ?: 800L).coerceIn(200L, 5000L)

        fun from(
            rate: String?,
            smoothing: String?,
            shakeThreshold: String? = null,
            shakeDebounceMs: String? = null,
        ): SensorConfig = SensorConfig(
            delayMicros = delayFor(rate),
            smoothingWindow = smoothingFor(smoothing),
            shakeThreshold = shakeThresholdFor(shakeThreshold),
            shakeDebounceMs = shakeDebounceFor(shakeDebounceMs),
        )
    }
}
