package com.magec.runtime.plugins.translate

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Text translated with the language pair used. */
data class TranslatedText(
    val text: String,
    val from: String,
    val to: String,
)

/**
 * Factory plugin: on-device translation with ML Kit.
 *
 * Each language pair's model (~30 MB) downloads the first time
 * (requires network; `wifiOnly` restricts it to WiFi) and remains available without
 * connection. The translation is real and offline once the model is downloaded:
 * it is not delegated to the cloud nor to the `openai` plugin.
 *
 * Configuration in app.yaml:
 * ```yaml
 * plugins:
 *   - id: translate
 *     version: "1.0.0"
 *     config: {from: "en", to: "es", wifiOnly: "true"}
 * ```
 *
 * Acciones:
 * - `translate.text` (`text`, `from?`, `to?`) → `{text, from, to, sameLanguage}`
 * - `translate.model` (`from?`, `to?`) -> downloads the model -> `{from, to, downloaded}`
 * - `translate.languages` -> `{languages}` (codes supported by this ML Kit version)
 *
 * No screen: translation is an action; chain it with `openai`/`tts`.
 */
class TranslatePlugin : MagecPlugin {
    override val id = "translate"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = TranslateConfig()

    private var lastPairKey: String? = null
    private var lastTranslator: Translator? = null

    override fun configure(config: Map<String, String>) {
        this.config = TranslateConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun onTeardown() {
        // The Translator retains the downloaded model's client: it
        // closes and re-arms on next use (same pattern as the
        // cambiar de par de idiomas).
        lastTranslator?.close()
        lastTranslator = null
        lastPairKey = null
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun screens(): List<PluginScreen> = emptyList()

    override fun register(registry: PluginRegistry) {
        registry.registerAction("translate.text") { input ->
            val text = TranslateSupport.validateText(input.params["text"] as? String)
            val from = TranslateSupport.normalizeOrError(
                (input.params["from"] as? String) ?: config.from, "from"
            )
            val to = TranslateSupport.normalizeOrError(
                (input.params["to"] as? String) ?: config.to, "to"
            )

            when {
                text.isFailure -> ActionResult.Error(text.exceptionOrNull()?.message ?: "Texto no válido")
                from.isFailure -> ActionResult.Error(from.exceptionOrNull()?.message ?: "Idioma origen no válido")
                to.isFailure -> ActionResult.Error(to.exceptionOrNull()?.message ?: "Idioma destino no válido")
                else -> {
                    val source = requireLanguage(from.getOrThrow(), "from")
                    val target = requireLanguage(to.getOrThrow(), "to")
                    when {
                        source.isFailure -> ActionResult.Error(source.exceptionOrNull()?.message ?: "Idioma no soportado")
                        target.isFailure -> ActionResult.Error(target.exceptionOrNull()?.message ?: "Idioma no soportado")
                        else -> translate(text.getOrThrow(), source.getOrThrow(), target.getOrThrow()).fold(
                            onSuccess = { result ->
                                ActionResult.Success(
                                    mapOf(
                                        "text" to result.text,
                                        "from" to result.from,
                                        "to" to result.to,
                                        "sameLanguage" to TranslateSupport.sameLanguage(result.from, result.to),
                                    )
                                )
                            },
                            onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo traducir") },
                        )
                    }
                }
            }
        }

        registry.registerAction("translate.model") { input ->
            val from = TranslateSupport.normalizeOrError(
                (input.params["from"] as? String) ?: config.from, "from"
            )
            val to = TranslateSupport.normalizeOrError(
                (input.params["to"] as? String) ?: config.to, "to"
            )
            if (from.isFailure || to.isFailure) {
                ActionResult.Error(
                    from.exceptionOrNull()?.message ?: to.exceptionOrNull()?.message ?: "Idiomas no válidos"
                )
            } else {
                val source = requireLanguage(from.getOrThrow(), "from")
                val target = requireLanguage(to.getOrThrow(), "to")
                if (source.isFailure || target.isFailure) {
                    ActionResult.Error(
                        source.exceptionOrNull()?.message ?: target.exceptionOrNull()?.message ?: "Idioma no soportado"
                    )
                } else {
                    downloadModel(source.getOrThrow(), target.getOrThrow()).fold(
                        onSuccess = {
                            ActionResult.Success(
                                mapOf("from" to from.getOrThrow(), "to" to to.getOrThrow(), "downloaded" to true)
                            )
                        },
                        onFailure = { error -> ActionResult.Error(error.message ?: "No se pudo descargar el modelo") },
                    )
                }
            }
        }

        registry.registerAction("translate.languages") {
            ActionResult.Success(
                mapOf("languages" to TranslateLanguage.getAllLanguages().sorted().joinToString(","))
            )
        }
    }

    // --- Internal API (also testable from the plugin) ---------------------

    /** Translates [text] from [from] to [to], downloading the model when missing. */
    suspend fun translate(text: String, from: String, to: String): Result<TranslatedText> = runCatchingCancellable {
        val translator = translatorFor(from, to)
        translator.downloadModelIfNeeded(conditions()).await()
        TranslatedText(
            text = translator.translate(text).await(),
            from = from,
            to = to,
        )
    }.recoverCatching { error ->
        throw describe(error)
    }

    /** Forces the download of the pair's model (useful before going offline). */
    suspend fun downloadModel(from: String, to: String): Result<Unit> = runCatchingCancellable {
        translatorFor(from, to).downloadModelIfNeeded(conditions()).await()
        Unit
    }.recoverCatching { error ->
        throw describe(error)
    }

    /**
     * Validates a code against ML Kit's real list. Returns a readable
     * error with examples when it is not supported.
     */
    fun requireLanguage(code: String, parameter: String): Result<String> =
        if (TranslateLanguage.fromLanguageTag(code) != null) {
            Result.success(code)
        } else {
            Result.failure(
                IllegalArgumentException(
                    "translate: '$code' no es un idioma soportado para '$parameter'. " +
                        "Ejemplos: en, es, fr, de, pt, it, ca, zh, ja, ar…"
                )
            )
        }

    /** Download conditions per configuration. */
    fun conditions(): DownloadConditions =
        DownloadConditions.Builder().apply {
            if (config.wifiOnly) requireWifi()
        }.build()

    private fun translatorFor(from: String, to: String): Translator {
        val key = "$from->$to"
        if (key != lastPairKey) {
            lastTranslator?.close()
            lastTranslator = Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(from)
                    .setTargetLanguage(to)
                    .build()
            )
            lastPairKey = key
        }
        return lastTranslator
            ?: throw IllegalStateException("No se pudo crear el traductor $from→$to")
    }

    /** Turns ML Kit failures into messages with context. */
    private fun describe(error: Throwable): Throwable {
        val message = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
        val detail = if (config.wifiOnly) " (descarga restringida a WiFi)" else ""
        return IllegalStateException("Traducción on-device fallida$detail: $message", error)
    }
}

/** `Task` de Play Services → suspend, sin dependencia extra. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value ->
        if (continuation.isActive) continuation.resume(value)
    }
    addOnFailureListener { error ->
        if (continuation.isActive) continuation.resumeWithException(error)
    }
    addOnCanceledListener {
        if (continuation.isActive) {
            continuation.resumeWithException(IllegalStateException("La tarea de ML Kit fue cancelada"))
        }
    }
}

/**
 * `runCatching` that respects structured cancellation: an
 * `CancellationException` se relanza en vez de convertirse en
 * `Result.failure` (the ML Kit model download is cancellable).
 */
private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (t: Throwable) {
        Result.failure(t)
    }
