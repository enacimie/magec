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

/** Texto traducido con el par de idiomas usado. */
data class TranslatedText(
    val text: String,
    val from: String,
    val to: String,
)

/**
 * Plugin de fábrica: traducción on-device con ML Kit.
 *
 * El modelo de cada par de idiomas (~30 MB) se descarga la primera vez
 * (requiere red; `wifiOnly` lo restringe a WiFi) y queda disponible sin
 * conexión. La traducción es real y offline una vez descargado el modelo:
 * no se delega en la nube ni en el plugin `openai`.
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: translate
 *     version: "1.0.0"
 *     config: {from: "en", to: "es", wifiOnly: "true"}
 * ```
 *
 * Acciones:
 * - `translate.text` (`text`, `from?`, `to?`) → `{text, from, to, sameLanguage}`
 * - `translate.model` (`from?`, `to?`) → descarga el modelo → `{from, to, downloaded}`
 * - `translate.languages` → `{languages}` (códigos soportados por esta versión de ML Kit)
 *
 * Sin pantalla: la traducción es una acción; encadena con `openai`/`tts`.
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
        // El Translator retiene el cliente del modelo descargado: se
        // cierra y se rearma al siguiente uso (mismo patrón que al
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

    // ─── API interna (también testeable desde el plugin) ─────────────────

    /** Traduce [text] del idioma [from] al [to], descargando el modelo si falta. */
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

    /** Fuerza la descarga del modelo del par (útil antes de ir sin conexión). */
    suspend fun downloadModel(from: String, to: String): Result<Unit> = runCatchingCancellable {
        translatorFor(from, to).downloadModelIfNeeded(conditions()).await()
        Unit
    }.recoverCatching { error ->
        throw describe(error)
    }

    /**
     * Valida un código contra la lista real de ML Kit. Devuelve un error
     * legible con ejemplos cuando no está soportado.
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

    /** Condiciones de descarga según configuración. */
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

    /** Convierte los fallos de ML Kit en mensajes con contexto. */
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
 * `runCatching` que respeta la cancelación estructurada: una
 * `CancellationException` se relanza en vez de convertirse en
 * `Result.failure` (la descarga del modelo ML Kit es cancelable).
 */
private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (t: Throwable) {
        Result.failure(t)
    }
