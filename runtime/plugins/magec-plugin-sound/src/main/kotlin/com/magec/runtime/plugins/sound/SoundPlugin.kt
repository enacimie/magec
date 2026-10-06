package com.magec.runtime.plugins.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.VibrationEffect
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent

/**
 * Plugin de fábrica: sonido.
 *
 * Tonos sintetizados en el dispositivo (sin ficheros ni assets — una
 * mini-app no puede empaquetar recursos binarios), reproducción de ficheros
 * o URLs de audio y vibración.
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: sound
 *     version: "1.0.0"
 *     config: {volume: "0.7", waveform: "square", durationMs: "250"}
 * ```
 *
 * Acciones:
 * - `sound.tone` (`frequency` Hz o `note` p. ej. "A4", `durationMs?`, `volume?`, `waveform?`)
 *   → `{frequency, durationMs, waveform, frames}`
 * - `sound.play` (`path` o `uri`) → `{source, durationMs}`
 * - `sound.stop` → `{stopped: true}`
 * - `sound.vibrate` (`durationMs?` o `pattern?` "0,200,100,200") → `{pattern}`
 */
class SoundPlugin : MagecPlugin {
    override val id = "sound"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = SoundConfig()

    /** Última reproducción activa (tono o fichero), para `sound.stop`. */
    private var toneTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null

    override fun configure(config: Map<String, String>) {
        this.config = SoundConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("sound.tone") { input ->
            val frequency = ToneSynth.resolveFrequency(
                frequency = SoundParams.string(input.params, "frequency"),
                note = SoundParams.string(input.params, "note"),
            )
            if (frequency == null) {
                ActionResult.Error(
                    "sound.tone requires 'frequency' (20–20000 Hz) or 'note' (p. ej. \"A4\", \"C#3\")"
                )
            } else {
                val durationMs = SoundParams.int(input.params, "durationMs", config.durationMs, SoundConfig.DURATION_RANGE)
                val volume = SoundParams.float(input.params, "volume", config.volume, 0f..1f)
                val waveform = SoundParams.string(input.params, "waveform")
                    ?.let { ToneSynth.parseWaveform(it) } ?: config.waveform
                tone(frequency, durationMs, volume, waveform).fold(
                    onSuccess = { frames ->
                        ActionResult.Success(
                            mapOf(
                                "frequency" to frequency.toString(),
                                "durationMs" to durationMs.toString(),
                                "waveform" to waveform.name.lowercase(),
                                "frames" to frames.toString(),
                            )
                        )
                    },
                    onFailure = { ActionResult.Error(it.message ?: "Tone playback failed") },
                )
            }
        }

        registry.registerAction("sound.play") { input ->
            val source = SoundParams.string(input.params, "path")
                ?: SoundParams.string(input.params, "uri")
            if (source == null) {
                ActionResult.Error("sound.play requires 'path' or 'uri'")
            } else {
                play(source).fold(
                    onSuccess = { durationMs ->
                        ActionResult.Success(mapOf("source" to source, "durationMs" to durationMs.toString()))
                    },
                    onFailure = { ActionResult.Error(it.message ?: "Audio playback failed") },
                )
            }
        }

        registry.registerAction("sound.stop") {
            stop()
            ActionResult.Success(mapOf("stopped" to true))
        }

        registry.registerAction("sound.vibrate") { input ->
            val pattern = SoundParams.string(input.params, "pattern")
            val durationMs = SoundParams.int(input.params, "durationMs", config.vibrateMs, SoundConfig.VIBRATE_RANGE)
            vibrate(durationMs, pattern).fold(
                onSuccess = { used ->
                    ActionResult.Success(mapOf("pattern" to used.joinToString(",")))
                },
                onFailure = { ActionResult.Error(it.message ?: "Vibration failed") },
            )
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "sound/pad",
            label = "Sonidos",
        ) { navController: NavController -> SoundPadScreen(navController, this) },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    /** Sintetiza y reproduce un tono; devuelve el número de muestras. */
    suspend fun tone(
        frequency: Double,
        durationMs: Int = config.durationMs,
        volume: Float = config.volume,
        waveform: ToneSynth.Waveform = config.waveform,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val samples = ToneSynth.synthesize(
                frequency = frequency,
                durationMs = durationMs,
                sampleRate = config.sampleRate,
                volume = volume,
                waveform = waveform,
            )
            val bytes = ToneSynth.byteCount(samples)
            val minBuffer = AudioTrack.getMinBufferSize(
                config.sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            require(minBuffer > 0) { "El dispositivo no admite salida PCM a ${config.sampleRate} Hz" }

            stopTone()
            val track = AudioTrack(
                AudioManager.STREAM_MUSIC,
                config.sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(bytes, minBuffer),
                AudioTrack.MODE_STATIC,
            )
            val written = track.write(samples, 0, samples.size)
            if (written != samples.size) {
                track.release()
                throw IllegalStateException("AudioTrack only accepted $written of ${samples.size} samples")
            }
            toneTrack = track
            track.play()
            samples.size
        }
    }

    /** Reproduce un fichero local o una URL de audio; devuelve la duración. */
    suspend fun play(source: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val context = context()
            stopPlayer()
            val player = MediaPlayer().apply {
                try {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    if (source.startsWith("content://") || source.startsWith("http://") || source.startsWith("https://")) {
                        setDataSource(context, android.net.Uri.parse(source))
                    } else {
                        setDataSource(source)
                    }
                    prepare()
                } catch (t: Throwable) {
                    // prepare()/setDataSource fallido no debe filtrar el player:
                    // aún no está en `mediaPlayer` y nadie lo liberaría.
                    release()
                    throw t
                }
            }
            mediaPlayer = player
            val duration = player.duration
            player.start()
            duration
        }
    }

    /** Vibra un pulso o un patrón ("espera,vibra,espera,…"). */
    suspend fun vibrate(durationMs: Int = config.vibrateMs, pattern: String? = null): Result<LongArray> =
        runCatching {
            val context = context()
            val vibrator = vibratorOf(context)
                ?: throw IllegalStateException("El dispositivo no tiene vibrador")

            val timings = if (!pattern.isNullOrBlank()) {
                val parsed = pattern.split(",").map { it.trim().toLongOrNull() }
                if (parsed.any { it == null }) {
                    throw IllegalArgumentException("sound.vibrate: 'pattern' debe ser una lista de ms separada por comas")
                }
                parsed.map { it!! }.toLongArray()
            } else {
                longArrayOf(0, durationMs.toLong().coerceIn(SoundConfig.VIBRATE_RANGE.first.toLong(), SoundConfig.VIBRATE_RANGE.last.toLong()))
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
            timings
        }

    /** Detiene tono y reproductor. */
    fun stop() {
        stopTone()
        stopPlayer()
    }

    private fun stopTone() {
        toneTrack?.runCatching {
            if (playState == AudioTrack.PLAYSTATE_PLAYING) stop()
            release()
        }
        toneTrack = null
    }

    private fun stopPlayer() {
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
    }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()

    private fun vibratorOf(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}
