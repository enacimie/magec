package com.magec.runtime.plugins.openai

import android.util.Base64
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Factory plugin: AI compatible with the OpenAI API.
 *
 * Works with OpenAI and with any compatible provider (OpenRouter, Groq,
 * Together, Ollama, vLLM, LM Studio...) by changing `baseUrl`/`model` - the same
 * chat, audio and image schema.
 *
 * Configuration in app.yaml (the key is ALWAYS via `secret.NAME`, never literal):
 * ```yaml
 * secrets: [OPENAI_API_KEY]
 * plugins:
 *   - id: openai
 *     version: "1.0.0"
 *     config:
 *       apiKey: "secret.OPENAI_API_KEY"
 *       baseUrl: "https://openrouter.ai/api/v1"
 *       model: "openai/gpt-4o-mini"
 *       system: "Eres un asistente breve."
 * ```
 *
 * Acciones:
 * - `openai.converse` (`message`, `imageBase64?`, `imageUrl?`, `imageMimeType?` —sniff si falta—, `videoBase64?`, `videoUrl?`, `model?`) → `{reply, model, finishReason}`
 *   (video: OpenRouter's `video_url` part; only models with `video` input)
 * - `openai.reset` → `{cleared: true}`
 * - `openai.transcribe` (`audioBase64`, `language?`, `prompt?`, `mimeType?` —sniff si falta—, `model?`) → `{text}`
 * - `openai.speak` (`text`, `voice?`, `format?`, `model?`) → `{audioBase64, mimeType}`
 * - `openai.generateImage` (`prompt`, `size?`, `count?`, `model?`) → `{imageBase64, revisedPrompt}`
 * - `openai.generateVideo` (`prompt`, `duration?`, `resolution?`, `aspectRatio?`, `generateAudio?`, `model?`,
 *   `pollIntervalMs?`, `timeoutMs?`) -> `{videoUrl, status, jobId}` (OpenRouter only, asynchronous with polling)
 *
 * Pantalla: `type: plugin`, `plugin: openai`, `screen: chat`.
 */
class OpenAiPlugin : MagecPlugin {
    override val id = "openai"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null
    private var config = OpenAiConfig()

    /** Conversation history (user/assistant pairs; the system prompt goes apart). */
    private val history = mutableListOf<JsonObject>()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private var clientHolder: Lazy<HttpClient> = lazy { createClient() }

    /** Shared client; visible for life-cycle tests. */
    internal val client: HttpClient get() = clientHolder.value

    private fun createClient(): HttpClient =
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 120_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 120_000
            }
        }

    override fun onTeardown() {
        // Without use there is no client to close (creating one just to close it
        // would spin threads for nothing); after closing, the lazy re-arms
        // so the plugin stays usable.
        if (clientHolder.isInitialized()) {
            runCatching { clientHolder.value.close() }
            clientHolder = lazy { createClient() }
        }
    }

    override fun configure(config: Map<String, String>) {
        this.config = OpenAiConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        registry.registerAction("openai.converse") { input ->
            val message = input.params["message"] as? String
            val hasMedia = input.params["imageBase64"] != null ||
                input.params["imageUrl"] != null ||
                input.params["videoBase64"] != null ||
                input.params["videoUrl"] != null
            if (message.isNullOrBlank() && !hasMedia) {
                ActionResult.Error("openai.converse requires a 'message' (or an image/video)")
            } else {
                converse(
                    text = message,
                    imageBase64 = input.params["imageBase64"] as? String,
                    imageUrl = input.params["imageUrl"] as? String,
                    imageMimeType = input.params["imageMimeType"] as? String,
                    videoBase64 = input.params["videoBase64"] as? String,
                    videoUrl = input.params["videoUrl"] as? String,
                    modelOverride = input.params["model"] as? String,
                ).fold(
                    onSuccess = { reply ->
                        ActionResult.Success(
                            mapOf(
                                "reply" to reply.text,
                                "model" to (reply.model ?: ""),
                                "finishReason" to (reply.finishReason ?: ""),
                            )
                        )
                    },
                    onFailure = { ActionResult.Error(it.message ?: "OpenAI request failed") },
                )
            }
        }

        registry.registerAction("openai.reset") {
            history.clear()
            ActionResult.Success(mapOf("cleared" to true))
        }

        registry.registerAction("openai.transcribe") { input ->
            val audioBase64 = input.params["audioBase64"] as? String
            if (audioBase64.isNullOrBlank()) {
                ActionResult.Error("openai.transcribe requires 'audioBase64'")
            } else {
                transcribe(
                    audioBase64 = audioBase64,
                    language = input.params["language"] as? String,
                    prompt = input.params["prompt"] as? String,
                    mimeType = input.params["mimeType"] as? String,
                    modelOverride = input.params["model"] as? String,
                ).fold(
                    onSuccess = { text -> ActionResult.Success(mapOf("text" to text)) },
                    onFailure = { ActionResult.Error(it.message ?: "Transcription failed") },
                )
            }
        }

        registry.registerAction("openai.speak") { input ->
            val text = input.params["text"] as? String
            if (text.isNullOrBlank()) {
                ActionResult.Error("openai.speak requires 'text'")
            } else {
                speak(
                    text = text,
                    voice = input.params["voice"] as? String,
                    format = input.params["format"] as? String,
                    modelOverride = input.params["model"] as? String,
                ).fold(
                    onSuccess = { (base64, format) ->
                        ActionResult.Success(
                            mapOf(
                                "audioBase64" to base64,
                                "mimeType" to mimeFor(format),
                                "format" to format,
                            )
                        )
                    },
                    onFailure = { ActionResult.Error(it.message ?: "Speech synthesis failed") },
                )
            }
        }

        registry.registerAction("openai.generateImage") { input ->
            val prompt = input.params["prompt"] as? String
            if (prompt.isNullOrBlank()) {
                ActionResult.Error("openai.generateImage requires 'prompt'")
            } else {
                generateImage(
                    prompt = prompt,
                    size = input.params["size"] as? String,
                    count = (input.params["count"] as? String)?.toIntOrNull() ?: 1,
                    modelOverride = input.params["model"] as? String,
                ).fold(
                    onSuccess = { result ->
                        ActionResult.Success(
                            mapOf(
                                "imageBase64" to (result.base64 ?: ""),
                                "revisedPrompt" to (result.revisedPrompt ?: ""),
                            )
                        )
                    },
                    onFailure = { ActionResult.Error(it.message ?: "Image generation failed") },
                )
            }
        }

        registry.registerAction("openai.generateVideo") { input ->
            val prompt = input.params["prompt"] as? String
            if (prompt.isNullOrBlank()) {
                ActionResult.Error("openai.generateVideo requires 'prompt'")
            } else {
                generateVideo(
                    prompt = prompt,
                    duration = (input.params["duration"] as? String)?.toIntOrNull(),
                    resolution = input.params["resolution"] as? String,
                    aspectRatio = input.params["aspectRatio"] as? String,
                    generateAudio = (input.params["generateAudio"] as? String)?.toBooleanStrictOrNull(),
                    modelOverride = input.params["model"] as? String,
                    pollIntervalMs = (input.params["pollIntervalMs"] as? String)?.toLongOrNull()
                        ?.coerceIn(5_000L, 120_000L) ?: 20_000L,
                    timeoutMs = (input.params["timeoutMs"] as? String)?.toLongOrNull()
                        ?.coerceIn(10_000L, 1_800_000L) ?: 300_000L,
                ).fold(
                    onSuccess = { result ->
                        if (result.videoUrl.isNullOrBlank()) {
                            // A live job without a video when the timeout runs out: this is
                            // not a success (an empty `${result.videoUrl}` would
                            // reproduce nada). El jobId permite reintentar.
                            ActionResult.Error(
                                "openai.generateVideo: el trabajo ${result.jobId} no terminó a tiempo " +
                                    "(estado: ${result.status}); reintenta con más timeoutMs",
                            )
                        } else {
                            ActionResult.Success(
                                mapOf(
                                    "videoUrl" to result.videoUrl,
                                    "status" to result.status,
                                    "jobId" to result.jobId,
                                )
                            )
                        }
                    },
                    onFailure = { ActionResult.Error(it.message ?: "Video generation failed") },
                )
            }
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "openai/chat",
            label = "Chat IA",
        ) { navController: NavController -> OpenAiChatScreen(navController, this) },
    )

    override fun config(): PluginConfig? = pluginConfig

    // --- Logic shared by actions and screen ---

    suspend fun converse(
        text: String?,
        imageBase64: String? = null,
        imageUrl: String? = null,
        imageMimeType: String? = null,
        videoBase64: String? = null,
        videoUrl: String? = null,
        modelOverride: String? = null,
    ): Result<OpenAiPayloads.ChatReply> = runCatchingCancellable {
        checkApiKey()
        val hasMedia = !imageBase64.isNullOrBlank() || !imageUrl.isNullOrBlank() ||
            !videoBase64.isNullOrBlank() || !videoUrl.isNullOrBlank()
        val userMessage = if (hasMedia) {
            OpenAiPayloads.userMultimodalMessage(
                text, imageBase64, imageUrl,
                imageMimeType = imageMimeType,
                videoBase64 = videoBase64, videoUrl = videoUrl,
            )
        } else {
            OpenAiPayloads.userTextMessage(text.orEmpty())
        }
        val messages = buildList {
            if (config.system.isNotBlank()) add(OpenAiPayloads.systemMessage(config.system))
            addAll(history)
            add(userMessage)
        }
        val body = json.encodeToString(JsonObject.serializer(), OpenAiPayloads.chatRequest(config, messages, modelOverride))
        val response = client.post(config.chatEndpoint) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            setBody(body)
        }
        val text = response.bodyAsText()
        if (response.status.value >= 400) {
            throw IllegalStateException(httpError(response.status.value, text))
        }
        val reply = OpenAiPayloads.parseReply(Json.parseToJsonElement(text))
            ?: throw IllegalStateException("OpenAI: unexpected response shape")
        history += userMessage
        history += OpenAiPayloads.assistantMessage(reply.text)
        OpenAiPayloads.trimHistory(history, config.maxHistory)
        reply
    }

    suspend fun transcribe(
        audioBase64: String,
        language: String? = null,
        prompt: String? = null,
        mimeType: String? = null,
        modelOverride: String? = null,
    ): Result<String> = runCatchingCancellable {
        checkApiKey()
        val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
        // Real MIME (explicit mimeType -> magic-bytes sniff -> mp4): the
        // multipart no longer lies with "audio/m4a" for a `speak` MP3 (P6).
        val mime = (mimeType?.takeIf { it.isNotBlank() } ?: OpenAiPayloads.sniffAudioMime(audioBase64))
            .substringBefore(';').trim()
        val ext = OpenAiPayloads.audioExtensionFor(mime)
        val response = client.post(config.transcriptionsEndpoint) {
            header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append(
                            "file", bytes,
                            Headers.build {
                                append(HttpHeaders.ContentType, mime)
                                append(HttpHeaders.ContentDisposition, "filename=\"audio.$ext\"")
                            }
                        )
                        append("model", modelOverride?.takeIf { it.isNotBlank() } ?: config.transcribeModel)
                        language?.takeIf { it.isNotBlank() }?.let { append("language", it) }
                        prompt?.takeIf { it.isNotBlank() }?.let { append("prompt", it) }
                    }
                )
            )
        }
        val text = response.bodyAsText()
        if (response.status.value >= 400) {
            throw IllegalStateException(httpError(response.status.value, text))
        }
        OpenAiPayloads.parseTranscription(Json.parseToJsonElement(text))
            ?: throw IllegalStateException("OpenAI: transcription response without text")
    }

    suspend fun speak(
        text: String,
        voice: String? = null,
        format: String? = null,
        modelOverride: String? = null,
    ): Result<Pair<String, String>> = runCatchingCancellable {
        checkApiKey()
        val requestedFormat = format?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: "mp3"
        val body = json.encodeToString(
            JsonObject.serializer(),
            OpenAiPayloads.speechRequest(
                text = text,
                model = modelOverride?.takeIf { it.isNotBlank() } ?: config.ttsModel,
                voice = voice?.takeIf { it.isNotBlank() } ?: config.ttsVoice,
                format = requestedFormat,
            )
        )
        val response = client.post(config.speechEndpoint) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            setBody(body)
        }
        if (response.status.value >= 400) {
            throw IllegalStateException(httpError(response.status.value, response.bodyAsText()))
        }
        val audio = response.body<ByteArray>()
        Base64.encodeToString(audio, Base64.NO_WRAP) to requestedFormat
    }

    suspend fun generateImage(
        prompt: String,
        size: String? = null,
        count: Int = 1,
        modelOverride: String? = null,
    ): Result<OpenAiPayloads.ImageResult> = runCatchingCancellable {
        checkApiKey()
        val body = json.encodeToString(
            JsonObject.serializer(),
            OpenAiPayloads.imageRequest(
                prompt = prompt,
                model = modelOverride?.takeIf { it.isNotBlank() } ?: config.imageModel,
                size = size,
                count = count.coerceIn(1, 4),
            )
        )
        val response = client.post(config.imagesEndpoint) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            setBody(body)
        }
        val text = response.bodyAsText()
        if (response.status.value >= 400) {
            throw IllegalStateException(httpError(response.status.value, text))
        }
        val result = OpenAiPayloads.parseImage(Json.parseToJsonElement(text))
        check(!result.base64.isNullOrBlank()) {
            "OpenAI: image response without b64_json (revisa 'response_format' del proveedor)"
        }
        result
    }

    /**
     * Generates a video (OpenRouter, asynchronous `POST /videos` API + polling).
     *
     * Always returns success with `status`: `completed` (with `videoUrl` and
     * `jobId`) or the last state seen (`pending`/`in_progress` when the
     * exhausted `timeoutMs`). `failed` and HTTP >= 400 are Error with the reason
     * of the provider. `videoUrl` requires the same Bearer to download
     * (OpenRouter's design, not ours): megabytes are not pulled into base64
     * en silencio.
     */
    suspend fun generateVideo(
        prompt: String,
        duration: Int? = null,
        resolution: String? = null,
        aspectRatio: String? = null,
        generateAudio: Boolean? = null,
        modelOverride: String? = null,
        pollIntervalMs: Long = 20_000L,
        timeoutMs: Long = 300_000L,
    ): Result<VideoResult> = runCatchingCancellable {
        checkApiKey()
        val model = modelOverride?.takeIf { it.isNotBlank() } ?: config.videoModel
        val submitBody = json.encodeToString(
            JsonObject.serializer(),
            OpenAiPayloads.videoJobRequest(
                model = model,
                prompt = prompt,
                duration = duration,
                resolution = resolution,
                aspectRatio = aspectRatio,
                generateAudio = generateAudio,
            )
        )
        val submitResponse = client.post(config.videosEndpoint) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            setBody(submitBody)
        }
        val submitText = submitResponse.bodyAsText()
        if (submitResponse.status.value >= 400) {
            throw IllegalStateException(httpError(submitResponse.status.value, submitText))
        }
        val submit = OpenAiPayloads.parseVideoSubmit(Json.parseToJsonElement(submitText))
            ?: throw IllegalStateException("OpenRouter: unexpected video submit shape")
        val startedAt = android.os.SystemClock.elapsedRealtime()
        var lastStatus = submit.status
        while (true) {
            val pollResponse = client.get(submit.pollingUrl) {
                header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
            }
            val pollText = pollResponse.bodyAsText()
            if (pollResponse.status.value >= 400) {
                throw IllegalStateException(httpError(pollResponse.status.value, pollText))
            }
            val status = OpenAiPayloads.parseVideoStatus(Json.parseToJsonElement(pollText))
                ?: throw IllegalStateException("OpenRouter: unexpected video status shape")
            lastStatus = status.status
            when (status.status) {
                "completed" -> {
                    val url = status.videoUrl
                    check(!url.isNullOrBlank()) {
                        "OpenRouter: job completed without unsigned_urls (jobId=${submit.jobId})"
                    }
                    return@runCatchingCancellable VideoResult(
                        videoUrl = url,
                        jobId = submit.jobId,
                        status = "completed",
                    )
                }
                "failed" -> throw IllegalStateException(
                    "OpenRouter: video generation failed" +
                        (status.error?.let { ": $it" }.orEmpty()) +
                        " (jobId=${submit.jobId})"
                )
                "cancelled", "expired" -> throw IllegalStateException(
                    "OpenRouter: video job ${status.status}" +
                        (status.error?.let { ": $it" }.orEmpty()) +
                        " (jobId=${submit.jobId})"
                )
            }
            if (android.os.SystemClock.elapsedRealtime() - startedAt >= timeoutMs) {
                return@runCatchingCancellable VideoResult(
                    videoUrl = null,
                    jobId = submit.jobId,
                    status = lastStatus,
                )
            }
            kotlinx.coroutines.delay(pollIntervalMs)
        }
        @Suppress("UNREACHABLE_CODE")
        throw IllegalStateException("unreachable")
    }

    /** Result of `generateVideo` (see its KDoc for the honest state). */
    data class VideoResult(
        val videoUrl: String?,
        val jobId: String,
        val status: String,
    )

    private fun checkApiKey() {
        check(config.apiKey.isNotBlank()) {
            "OpenAI: falta config.apiKey (usa secret.NOMBRE y declara 'secrets:' en app.yaml)"
        }
    }

    private fun httpError(status: Int, body: String): String {
        val providerMessage = OpenAiPayloads.parseError(body)
        return if (providerMessage != null) {
            "OpenAI HTTP $status: $providerMessage"
        } else {
            "OpenAI HTTP $status: ${body.take(200)}"
        }
    }

    private fun mimeFor(format: String): String = when (format) {
        "aac" -> "audio/aac"
        "opus" -> "audio/opus"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "pcm" -> "audio/L16"
        else -> "audio/mpeg"
    }
}

/**
 * `runCatching` that respects structured cancellation: an
 * `CancellationException` se relanza en vez de convertirse en
 * `Result.failure` (which would break cancellation and leave orphaned work,
 * e.g. the polling of `generateVideo`).
 */
private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (t: Throwable) {
        Result.failure(t)
    }
