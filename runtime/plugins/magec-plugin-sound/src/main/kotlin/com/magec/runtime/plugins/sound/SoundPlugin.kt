package com.magec.runtime.plugins.sound

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.VibrationEffect
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent

/**
 * Factory plugin: sound output, vibration and microphone level input.
 *
 * Synthesized tones on-device (no files or assets — a mini-app cannot
 * bundle binary resources), file/URL audio playback, vibration, and mic
 * level monitoring for blow/breath/voice-driven play (the OS shows the
 * mic indicator while monitoring; capture runs only between `monitor`
 * and `stopMonitor`).
 *
 * Configuration in app.yaml:
 * ```yaml
 * plugins:
 *   - id: sound
 *     version: "1.0.0"
 *     config: {volume: "0.7", waveform: "square", durationMs: "250"}
 * ```
 *
 * Actions:
 * - `sound.tone` (`frequency` Hz or `note` e.g. "A4", `durationMs?`, `volume?`, `waveform?`)
 *   → `{frequency, durationMs, waveform, frames}`
 * - `sound.play` (`path` or `uri`) → `{source, durationMs}`
 * - `sound.stop` → `{stopped: true}` (tone, player AND monitor)
 * - `sound.vibrate` (`durationMs?` or `pattern?` "0,200,100,200") → `{pattern}`
 * - `sound.monitor` (`intervalMs?` 50..2000, default 200) → `{monitoring, intervalMs}`
 *   (needs RECORD_AUDIO; without it returns an honest error pointing at
 *   `requestPermission: microphone`)
 * - `sound.stopMonitor` → `{monitoring: false}`
 *
 * Events: `sound.level` → `{rms, peak, db}` at `intervalMs`
 * (engine-paced; `throttleMs >= 100` still applies at subscription).
 * If capture dies mid-run, the flow emits `{error}` once and monitoring stops.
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

    private val levelFlow = MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 16)
    private val monitor = MicMonitor { level -> levelFlow.tryEmit(SoundLevel.asMap(level)) }
    private var monitorScope = newMonitorScope()

    override fun configure(config: Map<String, String>) {
        this.config = SoundConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun onTeardown() {
        monitor.stop()
        monitorScope.cancel()
        monitorScope = newMonitorScope()
        stopTone()
        stopPlayer()
    }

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

        registry.registerEvent("sound.level", levelFlow)

        registry.registerAction("sound.monitor") { input ->
            if (!microphoneGranted()) {
                ActionResult.Error("sound.monitor needs the microphone: add a 'requestPermission: microphone' button first")
            } else if (monitor.isMonitoring()) {
                ActionResult.Success(mapOf("monitoring" to true, "already" to true))
            } else {
                val intervalMs = SoundParams.int(input.params, "intervalMs", 200, 50..2000).toLong()
                val init = kotlinx.coroutines.CompletableDeferred<Result<Unit>>()
                monitorScope.launch {
                    monitor.run(intervalMs, onInit = { init.complete(it) }).onFailure { error ->
                        if (error !is kotlinx.coroutines.CancellationException) {
                            if (!init.isCompleted) init.complete(Result.failure(error))
                            levelFlow.tryEmit(mapOf("error" to (error.message ?: "microphone failed")))
                        }
                    }
                }
                // Espera real de la inicialización: success solo con el mic
                // abierto (antes se respondía monitoring:true a ciegas).
                val outcome = kotlinx.coroutines.withTimeoutOrNull(3_000) { init.await() }
                when {
                    outcome == null -> {
                        monitor.stop()
                        ActionResult.Error("El micrófono no llegó a inicializar en 3 s")
                    }
                    outcome.isSuccess -> ActionResult.Success(mapOf("monitoring" to true, "intervalMs" to intervalMs))
                    else -> ActionResult.Error(
                        "No se pudo abrir el micrófono: ${outcome.exceptionOrNull()?.message ?: "fallo desconocido"}",
                    )
                }
            }
        }

        registry.registerAction("sound.stopMonitor") {
            monitor.stop()
            ActionResult.Success(mapOf("monitoring" to false))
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

    /** Detiene tono, reproductor y monitor de micrófono. */
    fun stop() {
        stopTone()
        stopPlayer()
        monitor.stop()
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

    private fun microphoneGranted(): Boolean =
        ContextCompat.checkSelfPermission(context(), android.Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun newMonitorScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun vibratorOf(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}
