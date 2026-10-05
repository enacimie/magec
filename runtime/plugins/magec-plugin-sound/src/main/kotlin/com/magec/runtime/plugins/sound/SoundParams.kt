package com.magec.runtime.plugins.sound

/**
 * Lectura de parámetros de acción. Pura (JVM-testable).
 *
 * Los params llegan como `Any?`: literales de app.yaml, resultados de SEL o
 * valores `${result.x}` de una cadena de acciones — es decir, `String`,
 * números o null. Nada de conversiones silenciosas: si el valor no es
 * utilizable se devuelve el default o null.
 */
object SoundParams {

    fun string(params: Map<String, Any?>, key: String): String? =
        when (val value = params[key]) {
            is String -> value.trim().takeIf { it.isNotEmpty() }
            is Number -> value.toString()
            else -> null
        }

    fun int(params: Map<String, Any?>, key: String, default: Int, range: IntRange): Int {
        val parsed = when (val value = params[key]) {
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull() ?: value.trim().toDoubleOrNull()?.toInt()
            else -> null
        } ?: default
        return parsed.coerceIn(range.first, range.last)
    }

    fun float(params: Map<String, Any?>, key: String, default: Float, range: ClosedFloatingPointRange<Float>): Float {
        val parsed = when (val value = params[key]) {
            is Number -> value.toFloat()
            is String -> value.trim().toFloatOrNull()
            else -> null
        } ?: default
        return parsed.coerceIn(range.start, range.endInclusive)
    }

    fun double(params: Map<String, Any?>, key: String): Double? =
        when (val value = params[key]) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        }
}

/** Configuración declarada en app.yaml (`config:`), con límites aplicados. */
data class SoundConfig(
    val sampleRate: Int = ToneSynth.DEFAULT_SAMPLE_RATE,
    val volume: Float = 0.8f,
    val waveform: ToneSynth.Waveform = ToneSynth.Waveform.SINE,
    val durationMs: Int = 300,
    val vibrateMs: Int = 200,
) {
    companion object {
        val DURATION_RANGE = 20..10_000
        val VIBRATE_RANGE = 10..5_000
        val SAMPLE_RATE_RANGE = 8_000..48_000

        fun from(config: Map<String, String>): SoundConfig = SoundConfig(
            sampleRate = (config["sampleRate"]?.trim()?.toIntOrNull() ?: ToneSynth.DEFAULT_SAMPLE_RATE)
                .coerceIn(SAMPLE_RATE_RANGE.first, SAMPLE_RATE_RANGE.last),
            volume = (config["volume"]?.trim()?.toFloatOrNull() ?: 0.8f).coerceIn(0f, 1f),
            waveform = ToneSynth.parseWaveform(config["waveform"]) ?: ToneSynth.Waveform.SINE,
            durationMs = (config["durationMs"]?.trim()?.toIntOrNull() ?: 300)
                .coerceIn(DURATION_RANGE.first, DURATION_RANGE.last),
            vibrateMs = (config["vibrateMs"]?.trim()?.toIntOrNull() ?: 200)
                .coerceIn(VIBRATE_RANGE.first, VIBRATE_RANGE.last),
        )
    }
}
