package com.magec.runtime.plugins.tts

import android.content.Context
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import org.koin.java.KoinJavaComponent

/**
 * Plugin de fábrica: síntesis de voz nativa (TextToSpeech).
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
 */
class TtsPlugin : MagecPlugin {
    override val id = "tts"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null

    private var defaultLanguage: String = ""
    private var defaultRate: Float = 1.0f
    private var defaultPitch: Float = 1.0f

    private val engine: TtsEngine by lazy {
        val context = KoinJavaComponent.getKoin().get<Context>()
        TtsEngine(context)
    }

    override fun configure(config: Map<String, String>) {
        defaultLanguage = config["language"]?.trim().orEmpty()
        defaultRate = TtsSettings.parseFloat(config["rate"], 1.0f)
        defaultPitch = TtsSettings.parseFloat(config["pitch"], 1.0f)
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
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
