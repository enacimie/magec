package com.magec.runtime.plugins.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Síntesis PCM de tonos. Lógica pura (JVM-testable): el plugin solo aporta
 * la salida de audio ([android.media.AudioTrack]).
 */
object ToneSynth {

    const val DEFAULT_SAMPLE_RATE = 44_100

    /** Límites audibles útiles; fuera de ellos el tono no tiene sentido. */
    val AUDIBLE_RANGE = 20.0..20_000.0

    enum class Waveform { SINE, SQUARE, TRIANGLE, SAWTOOTH }

    private val SEMITONES = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
    private val NOTE_PATTERN = Regex("^([A-Ga-g])([#b]?)(-?[0-9])$")

    /** Interpreta un nombre de forma de onda; null si no se reconoce. */
    fun parseWaveform(value: String?): Waveform? =
        value?.trim()?.uppercase()?.replace("-", "")?.let { name ->
            Waveform.entries.firstOrNull { it.name == name }
        }

    /**
     * Frecuencia de una nota en notación anglosajona (`A4` = 440 Hz, `C#3`,
     * `Bb5`). Null si la nota no se reconoce.
     */
    fun noteFrequency(note: String?): Double? {
        val match = NOTE_PATTERN.find(note?.trim().orEmpty()) ?: return null
        val (letter, accidental, octaveText) = match.destructured
        val semitone = SEMITONES[letter[0].uppercaseChar()] ?: return null
        val shift = when (accidental) {
            "#" -> 1
            "b" -> -1
            else -> 0
        }
        val midi = (octaveText.toInt() + 1) * 12 + semitone + shift
        return midiToFrequency(midi)
    }

    /** Frecuencia de un número MIDI (A4 = 69 → 440 Hz). */
    fun midiToFrequency(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    /**
     * Resuelve la frecuencia a partir de `frequency` (Hz) o `note`.
     * Devuelve null si ninguno es válido — el llamador informa del error.
     */
    fun resolveFrequency(frequency: String?, note: String?): Double? {
        frequency?.trim()?.toDoubleOrNull()
            ?.takeIf { it in AUDIBLE_RANGE }
            ?.let { return it }
        return noteFrequency(note)
    }

    /**
     * Genera PCM 16-bit mono.
     *
     * Aplica un ataque de 10 ms y una caída de 30 ms para que el tono no
     * haga clic al empezar ni al terminar.
     */
    fun synthesize(
        frequency: Double,
        durationMs: Int,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        volume: Float = 0.8f,
        waveform: Waveform = Waveform.SINE,
    ): ShortArray {
        require(frequency in AUDIBLE_RANGE) {
            "frequency must be within ${AUDIBLE_RANGE.start}..${AUDIBLE_RANGE.endInclusive} Hz, got $frequency"
        }
        require(durationMs > 0) { "durationMs must be > 0, got $durationMs" }
        require(sampleRate >= 8_000) { "sampleRate must be >= 8000, got $sampleRate" }

        val frames = ((sampleRate.toLong() * durationMs) / 1000).toInt().coerceAtLeast(1)
        val amplitude = volume.coerceIn(0f, 1f) * Short.MAX_VALUE
        val attackFrames = (sampleRate * 0.010).toInt().coerceAtLeast(1)
        val releaseFrames = (sampleRate * 0.030).toInt().coerceAtLeast(1)
        val phaseStep = 2 * PI * frequency / sampleRate

        val samples = ShortArray(frames)
        var phase = 0.0
        for (i in 0 until frames) {
            val envelope = when {
                i < attackFrames -> i.toDouble() / attackFrames
                i >= frames - releaseFrames -> (frames - i).toDouble() / releaseFrames
                else -> 1.0
            }.coerceIn(0.0, 1.0)

            val normalized = phase / (2 * PI)
            val value = when (waveform) {
                Waveform.SINE -> sin(phase)
                Waveform.SQUARE -> if (normalized < 0.5) 1.0 else -1.0
                Waveform.TRIANGLE -> 2 * abs(2 * normalized - 1) - 1
                Waveform.SAWTOOTH -> 2 * normalized - 1
            }

            samples[i] = (value * envelope * amplitude).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()

            phase += phaseStep
            while (phase >= 2 * PI) phase -= 2 * PI
        }
        return samples
    }

    /** Bytes de un buffer PCM 16-bit. */
    fun byteCount(samples: ShortArray): Int = samples.size * 2
}
