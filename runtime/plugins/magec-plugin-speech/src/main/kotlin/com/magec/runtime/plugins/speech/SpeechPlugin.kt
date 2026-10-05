package com.magec.runtime.plugins.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent
import kotlin.coroutines.resume

/**
 * Plugin de fábrica: reconocimiento de voz (STT) con el servicio del
 * dispositivo (`SpeechRecognizer`), no una transcripción en la nube propia.
 *
 * La acción **suspende** hasta que hay resultado, así que encaja en las
 * cadenas `type: call` de app.yaml: voz → texto → `openai.converse` → `tts`.
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: speech
 *     version: "1.0.0"
 *     config: {language: "es", maxResults: "3", prompt: "Di algo"}
 * ```
 *
 * Acciones:
 * - `speech.listen` (`language?`, `prompt?`, `maxResults?`)
 *   → `{text, confidence, alternatives}`
 * - `speech.isAvailable` → `{available, service}`
 *
 * Pantalla: `type: plugin`, `plugin: speech`, `screen: listen`.
 */
class SpeechPlugin : MagecPlugin {
    override val id = "speech"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = SpeechConfig()

    override fun configure(config: Map<String, String>) {
        this.config = SpeechConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("speech.listen") { input ->
            val context = context()
            val maxResults = when (val raw = input.params["maxResults"]) {
                is Number -> raw.toInt()
                is String -> raw.trim().toIntOrNull() ?: config.maxResults
                else -> config.maxResults
            }.coerceIn(SpeechConfig.MAX_RESULTS_RANGE.first, SpeechConfig.MAX_RESULTS_RANGE.last)

            listen(
                context = context,
                language = input.params["language"] as? String,
                prompt = input.params["prompt"] as? String,
                maxResults = maxResults,
            ).fold(
                onSuccess = { outcome ->
                    ActionResult.Success(
                        mapOf(
                            "text" to outcome.text,
                            "confidence" to (outcome.confidence?.toString() ?: ""),
                            "alternatives" to outcome.alternatives.joinToString("|"),
                        )
                    )
                },
                onFailure = { error -> ActionResult.Error(error.message ?: "Reconocimiento de voz fallido") },
            )
        }

        registry.registerAction("speech.isAvailable") {
            val context = context()
            val (available, service) = availability(context)
            ActionResult.Success(mapOf("available" to available, "service" to (service ?: "")))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "speech/listen",
            label = "Dictado",
        ) { navController: NavController -> SpeechListenScreen(navController, this) },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    /**
     * Escucha hasta obtener un resultado (o un error). [onPartial] recibe las
     * transcripciones intermedias; solo tiene sentido con `partialResults`.
     */
    suspend fun listen(
        context: Context,
        language: String? = null,
        prompt: String? = null,
        maxResults: Int = config.maxResults,
        onPartial: (String) -> Unit = {},
    ): Result<SpeechSupport.RecognitionOutcome> = withContext(Dispatchers.Main) {
        val resolvedLanguage = SpeechSupport.normalizeLanguage(language, config.language)

        val (available, _) = availability(context)
        if (!available) {
            return@withContext Result.failure(
                IllegalStateException("El dispositivo no tiene servicio de reconocimiento de voz instalado")
            )
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext Result.failure(
                SecurityException("Falta el permiso de micrófono (RECORD_AUDIO)")
            )
        }

        suspendCancellableCoroutine { continuation ->
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, resolvedLanguage)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, resolvedLanguage)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, maxResults)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, config.partialResults)
                val resolvedPrompt = prompt?.takeIf { it.isNotBlank() } ?: config.prompt
                if (resolvedPrompt.isNotBlank()) {
                    putExtra(RecognizerIntent.EXTRA_PROMPT, resolvedPrompt)
                }
            }

            recognizer.setRecognitionListener(
                object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit

                    override fun onPartialResults(partialResults: Bundle?) {
                        val texts = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        texts?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onPartial)
                    }

                    override fun onResults(results: Bundle?) {
                        val outcome = SpeechSupport.bestResult(
                            texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION),
                            confidences = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.toList(),
                        )
                        recognizer.destroy()
                        if (!continuation.isActive) return
                        if (outcome == null) {
                            continuation.resume(
                                Result.failure(IllegalStateException(SpeechSupport.describeError(SpeechSupport.ERROR_NO_MATCH)))
                            )
                        } else {
                            continuation.resume(Result.success(outcome))
                        }
                    }

                    override fun onError(error: Int) {
                        recognizer.destroy()
                        if (!continuation.isActive) return
                        continuation.resume(
                            Result.failure(IllegalStateException(SpeechSupport.describeError(error)))
                        )
                    }
                }
            )

            continuation.invokeOnCancellation { recognizer.destroy() }
            recognizer.startListening(intent)
        }
    }

    /**
     * Disponibilidad del servicio de reconocimiento y paquete que lo ofrece.
     */
    fun availability(context: Context): Pair<Boolean, String?> {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return false to null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        val resolved = context.packageManager.resolveService(intent, 0)
        return true to resolved?.serviceInfo?.packageName
    }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()
}
