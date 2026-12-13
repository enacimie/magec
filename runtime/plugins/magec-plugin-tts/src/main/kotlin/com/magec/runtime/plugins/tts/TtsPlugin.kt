package com.magec.runtime.plugins.tts

import android.content.Context
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent

/**
 * Factory plugin: native speech synthesis (TextToSpeech).
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: tts
 *     version: "1.0.0"
 *     config:
 *       language: "es-ES"
 *       rate: "1.0"
 *       pitch: "1.0"
 * ```
 *
 * Acciones: `tts.speak` (`text`, `language?`, `rate?`, `pitch?`), `tts.stop`.
 * Resultado de `speak`: `{spoken: true}` o error legible.
 *
 * Events: `tts.done` -> `{text}` when an utterance finishes (allows
 * encadenar voz → acción → voz, p. ej. STT → chat → TTS).
 */
class TtsPlugin : MagecPlugin {
    override val id = "tts"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null

    private var defaultLanguage: String = ""
    private var defaultRate: Float = 1.0f
    private var defaultPitch: Float = 1.0f

    private var engineHolder: Lazy<TtsEngine> = lazy {
        val context = KoinJavaComponent.getKoin().get<Context>()
        TtsEngine(context)
    }
    private val engine: TtsEngine get() = engineHolder.value

    override fun onTeardown() {
        // Without use there is no engine to shut down (creating one just to shut it
        // un servicio para nada); tras apagar, el lazy se rearma para
        // que el plugin siga utilizable.
        if (engineHolder.isInitialized()) {
            runCatching { engineHolder.value.shutdown() }
            engineHolder = lazy {
                val context = KoinJavaComponent.getKoin().get<Context>()
                TtsEngine(context)
            }
        }
    }

    /** Eventos `tts.done` pendientes de coleccionar (capacidad acotada). */
    private val doneEvents = MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 8)

    /** Locuciones terminadas, como flujo para el registro de eventos (F3). */
    val done: SharedFlow<Map<String, Any?>> = doneEvents.asSharedFlow()

    /** `tts.beforeSpeaking` payloads waiting to be collected (bounded). */
    private val startEvents = MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 8)

    /** Utterances that just started, as a flow for the event registry. */
    val beforeSpeaking: SharedFlow<Map<String, Any?>> = startEvents.asSharedFlow()

    private val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Colector de `completed` activo (evita duplicarlo si register corre dos veces). */
    private var doneCollector: Job? = null

    /** Active `started` collector (avoids duplicating it if register runs twice). */
    private var startCollector: Job? = null

    override fun configure(config: Map<String, String>) {
        defaultLanguage = config["language"]?.trim().orEmpty()
        defaultRate = TtsSettings.parseFloat(config["rate"], 1.0f)
        defaultPitch = TtsSettings.parseFloat(config["pitch"], 1.0f)
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        // Declarar tts calienta el motor al arrancar (init asíncrono nativo)
        // para que el primer `speak` no tenga latencia; las locuciones que
        // terminan de verdad (`onDone` nativo, no `stop()`) alimentan `tts.done`.
        // Un solo colector: re-registrar no debe emitir cada done por duplicado.
        if (doneCollector == null) {
            doneCollector = eventScope.launch {
                engine.completed.map { text -> mapOf<String, Any?>("text" to text) }.collect { payload ->
                    doneEvents.emit(payload)
                }
            }
        }
        registry.registerEvent("tts.done", done)

        if (startCollector == null) {
            startCollector = eventScope.launch {
                engine.started.map { text -> mapOf<String, Any?>("text" to text) }.collect { payload ->
                    startEvents.emit(payload)
                }
            }
        }
        registry.registerEvent("tts.beforeSpeaking", beforeSpeaking)

        registry.registerAction("tts.speak") { input ->
            val text = input.params["text"] as? String
            if (text.isNullOrBlank()) {
                ActionResult.Error("tts.speak requires a 'text' parameter")
            } else {
                val voice = TtsSettings.voice(
                    languageTag = input.params["language"] as? String,
                    rate = input.params["rate"] as? String,
                    pitch = input.params["pitch"] as? String,
                    defaultLanguageTag = defaultLanguage,
                    defaultRate = defaultRate,
                    defaultPitch = defaultPitch,
                )
                val error = engine.speak(text, voice)
                if (error == null) {
                    ActionResult.Success(mapOf("spoken" to true, "text" to text))
                } else {
                    ActionResult.Error(error)
                }
            }
        }

        registry.registerAction("tts.stop") {
            engine.stop()
            ActionResult.Success(mapOf("stopped" to true))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "tts/speak",
            label = "Voz",
        ) { navController: NavController ->
            TtsSpeakScreen(
                navController = navController,
                engine = engine,
                defaultLanguage = defaultLanguage,
                defaultRate = defaultRate,
                defaultPitch = defaultPitch,
            )
        },
    )

    override fun config(): PluginConfig? = config
}
