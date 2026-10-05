package com.magec.runtime.plugins.sound

import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ToneSynthTest {

    @Test
    fun `note frequencies follow equal temperament`() {
        assertEquals(440.0, ToneSynth.noteFrequency("A4")!!, 0.01)
        assertEquals(261.63, ToneSynth.noteFrequency("C4")!!, 0.01)
        assertEquals(277.18, ToneSynth.noteFrequency("C#4")!!, 0.01)
        assertEquals(466.16, ToneSynth.noteFrequency("Bb4")!!, 0.01)
        assertEquals(523.25, ToneSynth.noteFrequency("C5")!!, 0.01)
        // Octavas: el doble de frecuencia.
        assertEquals(ToneSynth.noteFrequency("A3")!! * 2, ToneSynth.noteFrequency("A4")!!, 0.01)
    }

    @Test
    fun `unknown notes return null instead of a silent default`() {
        assertNull(ToneSynth.noteFrequency("H4"))
        assertNull(ToneSynth.noteFrequency("A"))
        assertNull(ToneSynth.noteFrequency(""))
        assertNull(ToneSynth.noteFrequency(null))
        assertNull(ToneSynth.noteFrequency("440"))
    }

    @Test
    fun `midi to frequency anchors on A4`() {
        assertEquals(440.0, ToneSynth.midiToFrequency(69), 0.001)
        assertEquals(220.0, ToneSynth.midiToFrequency(57), 0.001)
        assertEquals(880.0, ToneSynth.midiToFrequency(81), 0.001)
    }

    @Test
    fun `resolve frequency prefers hertz and validates the audible range`() {
        assertEquals(880.0, ToneSynth.resolveFrequency("880", "A4")!!, 0.001)
        assertEquals(440.0, ToneSynth.resolveFrequency(null, "A4")!!, 0.001)
        // Fuera de rango no se usa: cae a la nota.
        assertEquals(440.0, ToneSynth.resolveFrequency("99999", "A4")!!, 0.001)
        assertNull(ToneSynth.resolveFrequency("abc", "Z9"))
    }

    @Test
    fun `waveform names parse case and separator insensitively`() {
        assertEquals(ToneSynth.Waveform.SINE, ToneSynth.parseWaveform("sine"))
        assertEquals(ToneSynth.Waveform.SQUARE, ToneSynth.parseWaveform("SQUARE"))
        assertEquals(ToneSynth.Waveform.SAWTOOTH, ToneSynth.parseWaveform("saw-tooth"))
        assertEquals(ToneSynth.Waveform.TRIANGLE, ToneSynth.parseWaveform(" triangle "))
        assertNull(ToneSynth.parseWaveform("noise"))
        assertNull(ToneSynth.parseWaveform(null))
    }

    @Test
    fun `synth generates the expected number of frames`() {
        val samples = ToneSynth.synthesize(440.0, durationMs = 250, sampleRate = 44_100)
        assertEquals(44_100 * 250 / 1000, samples.size)
        assertEquals(samples.size * 2, ToneSynth.byteCount(samples))

        val short = ToneSynth.synthesize(440.0, durationMs = 1, sampleRate = 8_000)
        assertEquals(8, short.size)
    }

    @Test
    fun `envelope fades in and out to avoid clicks`() {
        val samples = ToneSynth.synthesize(440.0, durationMs = 500, volume = 1f)
        assertTrue(abs(samples.first().toInt()) < 200, "first sample should start near silence: ${samples.first()}")
        assertTrue(abs(samples.last().toInt()) < 800, "last sample should decay: ${samples.last()}")
        // En algún punto alcanza amplitud alta (no es silencio).
        val peak = samples.maxOf { abs(it.toInt()) }
        assertTrue(peak > Short.MAX_VALUE / 2, "peak too low: $peak")
    }

    @Test
    fun `volume scales amplitude and zero is silence`() {
        val loud = ToneSynth.synthesize(440.0, 300, volume = 1f).maxOf { abs(it.toInt()) }
        val soft = ToneSynth.synthesize(440.0, 300, volume = 0.25f).maxOf { abs(it.toInt()) }
        assertTrue(soft < loud / 2, "soft=$soft loud=$loud")

        val muted = ToneSynth.synthesize(440.0, 300, volume = 0f)
        assertTrue(muted.all { it.toInt() == 0 }, "volume 0 must be silence")
    }

    @Test
    fun `sine frequency matches the requested one by zero crossings`() {
        val sampleRate = 44_100
        val frequency = 440.0
        val samples = ToneSynth.synthesize(frequency, durationMs = 1000, sampleRate = sampleRate, volume = 1f)
        var crossings = 0
        for (i in 1 until samples.size) {
            if ((samples[i - 1].toInt() < 0 && samples[i].toInt() >= 0) ||
                (samples[i - 1].toInt() > 0 && samples[i].toInt() <= 0)
            ) {
                crossings++
            }
        }
        // Dos cruces por ciclo; tolerancia del 2 %.
        val measured = crossings / 2.0
        assertTrue(
            abs(measured - frequency) < frequency * 0.02,
            "measured $measured Hz, expected $frequency Hz"
        )
    }

    @Test
    fun `square wave only takes the extreme values`() {
        // 1 s: la envolvente (10 ms de ataque + 30 ms de caída) queda por
        // debajo del 10 % de las muestras, que es lo que toleramos a medias.
        val samples = ToneSynth.synthesize(440.0, 1000, volume = 1f, waveform = ToneSynth.Waveform.SQUARE)
        val amplitude = Short.MAX_VALUE.toInt()
        val mid = samples.filter { abs(it.toInt()) in (amplitude / 4)..(amplitude * 3 / 4) }
        assertTrue(mid.size < samples.size / 10, "too many mid-level samples: ${mid.size}/${samples.size}")
        assertTrue(samples.any { abs(it.toInt()) > amplitude * 0.9 }, "square wave should reach full amplitude")
    }

    @Test
    fun `invalid synthesis arguments fail loudly`() {
        assertThrows(IllegalArgumentException::class.java) { ToneSynth.synthesize(0.0, 100) }
        assertThrows(IllegalArgumentException::class.java) { ToneSynth.synthesize(30_000.0, 100) }
        assertThrows(IllegalArgumentException::class.java) { ToneSynth.synthesize(440.0, 0) }
        assertThrows(IllegalArgumentException::class.java) { ToneSynth.synthesize(440.0, 100, sampleRate = 100) }
    }
}

class SoundConfigTest {

    @Test
    fun `defaults are usable without configuration`() {
        val config = SoundConfig.from(emptyMap())
        assertEquals(44_100, config.sampleRate)
        assertEquals(0.8f, config.volume)
        assertEquals(ToneSynth.Waveform.SINE, config.waveform)
        assertEquals(300, config.durationMs)
        assertEquals(200, config.vibrateMs)
    }

    @Test
    fun `config values are parsed and clamped`() {
        val config = SoundConfig.from(
            mapOf(
                "sampleRate" to "22050",
                "volume" to "0.4",
                "waveform" to "square",
                "durationMs" to "250",
                "vibrateMs" to "90",
            )
        )
        assertEquals(22_050, config.sampleRate)
        assertEquals(0.4f, config.volume)
        assertEquals(ToneSynth.Waveform.SQUARE, config.waveform)
        assertEquals(250, config.durationMs)
        assertEquals(90, config.vibrateMs)

        val extreme = SoundConfig.from(
            mapOf(
                "sampleRate" to "1",
                "volume" to "9",
                "waveform" to "noise",
                "durationMs" to "-5",
                "vibrateMs" to "999999",
            )
        )
        assertEquals(SoundConfig.SAMPLE_RATE_RANGE.first, extreme.sampleRate)
        assertEquals(1f, extreme.volume)
        assertEquals(ToneSynth.Waveform.SINE, extreme.waveform, "unknown waveform falls back to sine")
        assertEquals(SoundConfig.DURATION_RANGE.first, extreme.durationMs)
        assertEquals(SoundConfig.VIBRATE_RANGE.last, extreme.vibrateMs)
    }

    @Test
    fun `garbage config keeps defaults instead of crashing`() {
        val config = SoundConfig.from(mapOf("sampleRate" to "abc", "volume" to "", "durationMs" to "x"))
        assertEquals(44_100, config.sampleRate)
        assertEquals(0.8f, config.volume)
        assertEquals(300, config.durationMs)
    }
}

class SoundParamsTest {

    @Test
    fun `reads strings and numbers uniformly`() {
        val params = mapOf<String, Any?>("a" to "  texto ", "b" to 42, "c" to 3.5, "d" to null, "e" to "  ")
        assertEquals("texto", SoundParams.string(params, "a"))
        assertEquals("42", SoundParams.string(params, "b"))
        assertEquals("3.5", SoundParams.string(params, "c"))
        assertNull(SoundParams.string(params, "d"))
        assertNull(SoundParams.string(params, "e"), "blank is not a value")
        assertNull(SoundParams.string(params, "missing"))
    }

    @Test
    fun `int coerces into range and falls back to default`() {
        val params = mapOf<String, Any?>("n" to "250", "big" to 99_999, "neg" to "-5", "bad" to "x")
        assertEquals(250, SoundParams.int(params, "n", 300, 20..1000))
        assertEquals(1000, SoundParams.int(params, "big", 300, 20..1000))
        assertEquals(20, SoundParams.int(params, "neg", 300, 20..1000))
        assertEquals(300, SoundParams.int(params, "bad", 300, 20..1000))
        assertEquals(300, SoundParams.int(params, "missing", 300, 20..1000))
        assertEquals(7, SoundParams.int(paramsOfDouble(), "d", 0, 0..10), "3.7 truncates to 3… but 7.9 to 7")
    }

    @Test
    fun `float and double parse strings and numbers`() {
        val params = mapOf<String, Any?>("v" to "0.35", "w" to 0.9, "bad" to "loud")
        assertEquals(0.35f, SoundParams.float(params, "v", 0.8f, 0f..1f), 0.0001f)
        assertEquals(0.9f, SoundParams.float(params, "w", 0.8f, 0f..1f), 0.0001f)
        assertEquals(0.8f, SoundParams.float(params, "bad", 0.8f, 0f..1f))
        assertEquals(1.5, SoundParams.double(mapOf("f" to "1.5"), "f")!!, 0.0001)
        assertEquals(2.0, SoundParams.double(mapOf("f" to 2), "f")!!, 0.0001)
        assertNull(SoundParams.double(mapOf("f" to "x"), "f"))
    }

    private fun paramsOfDouble(): Map<String, Any?> = mapOf("d" to 7.9)
}
