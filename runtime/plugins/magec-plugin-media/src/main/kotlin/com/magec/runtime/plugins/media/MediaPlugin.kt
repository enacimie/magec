package com.magec.runtime.plugins.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent

/** Current player state, for actions and screen. */
data class MediaState(
    val source: String?,
    val prepared: Boolean,
    val playing: Boolean,
    val looping: Boolean,
    val positionMs: Int,
    val durationMs: Int,
    val error: String?,
)

/**
 * Factory plugin: audio and video player.
 *
 * A single `MediaPlayer` owned by the plugin: actions control it
 * from app.yaml and the screen attaches a `SurfaceView` for video
 * (audio sounds the same without a surface). No new dependencies - Media3 is not used
 * over Media3/ExoPlayer, with the real limitations that implies: formats
 * supported by the platform and no foreground service (the
 * playback stops if the system reclaims the process).
 *
 * Configuration in app.yaml:
 * ```yaml
 * plugins:
 *   - id: media
 *     version: "1.0.0"
 *     config: {autoPlay: "true", loop: "false", volume: "1.0"}
 * ```
 *
 * Acciones:
 * - `media.play` (`source` — `content://`, `file://`, `http(s)://` o ruta)
 *   → `{source, durationMs, playing}`
 * - `media.pause` / `media.resume` / `media.stop` -> resulting state
 * - `media.seek` (`positionMs`) → `{positionMs}`
 * - `media.state` → `{source, prepared, playing, looping, positionMs, durationMs, error}`
 *
 * Pantalla: `type: plugin`, `plugin: media`, `screen: player`,
 * `params: {source: "https://.../video.mp4"}` (optional; without it you can
 * pasting a URL in the screen itself).
 *
 * Events: `media.completed` -> `{source}` when a playback finishes
 * (only without `loop`: in a loop there is no end).
 */
class MediaPlugin : MagecPlugin {
    override val id = "media"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = MediaConfig()

    private var player: MediaPlayer? = null
    private var currentSource: String? = null
    private var prepared = false
    private var lastError: String? = null
    private var videoSurface: Surface? = null

    /** Finished playbacks, as a flow for the registry (F3). */
    private val completedEvents = MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 1)
    val completed: SharedFlow<Map<String, Any?>> = completedEvents.asSharedFlow()

    override fun configure(config: Map<String, String>) {
        this.config = MediaConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun onTeardown() {
        // The plugin's MediaPlayer is its own (lives outside the screen), so
        // that teardown must release the native session even if audio keeps
        // sonando: stop() suelta y nullifica (P14). Idempotente: sin reproductor
        // activo no hace nada.
        runCatching { stop() }
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerEvent("media.completed", completed)

        registry.registerAction("media.play") { input ->
            val source = sourceOf(input.params)
            if (source == null) {
                ActionResult.Error(
                    "media.play requires 'source' (content://, file://, http(s):// o ruta absoluta)"
                )
            } else {
                play(source).fold(
                    onSuccess = { state ->
                        ActionResult.Success(
                            mapOf(
                                "source" to source,
                                "durationMs" to state.durationMs.toString(),
                                "playing" to state.playing,
                            )
                        )
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo reproducir") },
                )
            }
        }

        registry.registerAction("media.pause") {
            val current = state()
            if (!current.prepared) {
                ActionResult.Error("No hay nada preparado que pausar")
            } else {
                pause()
                ActionResult.Success(mapOf("paused" to true, "positionMs" to state().positionMs.toString()))
            }
        }

        registry.registerAction("media.resume") {
            val current = state()
            if (!current.prepared) {
                ActionResult.Error("No hay nada preparado que reanudar")
            } else {
                resume()
                ActionResult.Success(mapOf("playing" to state().playing, "positionMs" to state().positionMs.toString()))
            }
        }

        registry.registerAction("media.stop") {
            stop()
            ActionResult.Success(mapOf("stopped" to true))
        }

        registry.registerAction("media.seek") { input ->
            val position = when (val raw = input.params["positionMs"]) {
                is Number -> raw.toInt()
                is String -> raw.trim().toIntOrNull()
                else -> null
            }
            val current = state()
            if (position == null) {
                ActionResult.Error("media.seek requires 'positionMs' (milisegundos)")
            } else if (!current.prepared) {
                ActionResult.Error("No hay nada preparado al que hacer seek")
            } else {
                seekTo(position.coerceIn(0, maxOf(current.durationMs, 0)))
                ActionResult.Success(mapOf("positionMs" to state().positionMs.toString()))
            }
        }

        registry.registerAction("media.state") {
            val current = state()
            ActionResult.Success(
                mapOf(
                    "source" to (current.source ?: ""),
                    "prepared" to current.prepared,
                    "playing" to current.playing,
                    "looping" to current.looping,
                    "positionMs" to current.positionMs.toString(),
                    "durationMs" to current.durationMs.toString(),
                    "error" to (current.error ?: ""),
                )
            )
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "media/player",
            label = "Reproductor",
            composableWithParams = { navController: NavController, params: Map<String, String> ->
                MediaPlayerScreen(
                    navController = navController,
                    plugin = this,
                    initialSource = params["source"].orEmpty(),
                )
            },
        ) { navController: NavController -> MediaPlayerScreen(navController, this, "") },
    )

    // --- API also used by the screen ------------------------------------

    /**
     * Prepares and (per configuration) starts a source. Releases the previous one.
     * Preparation is synchronous on IO: network/format errors are
     * are returned as failures, not as background exceptions.
     */
    suspend fun play(source: String, autoPlay: Boolean = config.autoPlay): Result<MediaState> =
        withContext(Dispatchers.IO) {
            runCatching {
                releasePlayer()
                val context = context()
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()

                val created = MediaPlayer().apply {
                    try {
                        setAudioAttributes(attributes)
                        when (MediaSupport.sourceKind(source)) {
                            MediaSupport.SourceKind.CONTENT,
                            MediaSupport.SourceKind.REMOTE,
                            -> setDataSource(context, Uri.parse(source))

                            MediaSupport.SourceKind.LOCAL -> {
                                // file://path → path (setDataSource(String) no
                                // accepts the scheme prefix).
                                val path = if (source.startsWith("file://")) {
                                    Uri.parse(source).path ?: source.removePrefix("file://")
                                } else {
                                    source
                                }
                                setDataSource(path)
                            }

                            MediaSupport.SourceKind.UNKNOWN -> throw IllegalArgumentException(
                                "Fuente de medios no reconocida: '$source' (usa content://, file://, http(s):// o una ruta absoluta)"
                            )
                        }
                        setOnErrorListener { _, what, extra ->
                            lastError = "MediaPlayer error ($what/$extra)"
                            true
                        }
                        setOnCompletionListener {
                            completedEvents.tryEmit(mapOf("source" to source))
                        }
                        prepare()
                        setVolume(config.volume, config.volume)
                        isLooping = config.loop
                        videoSurface?.let { surface -> setSurface(surface) }
                    } catch (t: Throwable) {
                        // Without this, a failed prepare()/setDataSource leaves the
                        // native MediaPlayer (and its session) unreleased: `player`
                        // does not point to it yet and releasePlayer() would not see it.
                        release()
                        throw t
                    }
                }

                player = created
                currentSource = source
                prepared = true
                lastError = null
                if (autoPlay) created.start()
                state()
            }
        }

    /** Pausa si estaba reproduciendo; no falla si ya estaba en pausa. */
    fun pause() {
        player?.takeIf { it.isPlaying }?.pause()
    }

    /** Resumes when something is prepared and stopped (not after completion: for that, seek to 0). */
    fun resume() {
        val current = player ?: return
        if (!current.isPlaying) current.start()
    }

    /** Stops and releases the player. */
    fun stop() {
        releasePlayer()
        currentSource = null
        prepared = false
    }

    fun seekTo(positionMs: Int) {
        player?.let { current ->
            if (current.duration > 0) current.seekTo(positionMs.coerceIn(0, current.duration))
        }
    }

    /**
     * Attaches the screen's video surface (or removes it with null).
     * Safe before preparing: it is applied to the `MediaPlayer` as soon as one exists.
     */
    fun attachSurface(surface: Surface?) {
        videoSurface = surface
        player?.let { current ->
            runCatching { current.setSurface(surface) }
        }
    }

    fun state(): MediaState {
        val current = player
        return MediaState(
            source = currentSource,
            prepared = prepared && current != null,
            playing = current?.isPlaying == true,
            looping = current?.isLooping == true,
            positionMs = current?.currentPosition ?: -1,
            durationMs = current?.duration ?: -1,
            error = lastError,
        )
    }

    private fun releasePlayer() {
        player?.runCatching {
            if (isPlaying) stop()
            reset()
            release()
        }
        player = null
        prepared = false
    }

    private fun sourceOf(params: Map<String, Any?>): String? =
        (params["source"] ?: params["url"] ?: params["path"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()
}
