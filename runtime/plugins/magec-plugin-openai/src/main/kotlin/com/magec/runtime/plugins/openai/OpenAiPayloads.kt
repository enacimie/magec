package com.magec.runtime.plugins.openai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * OpenAI payload construction/parsing. Pure logic (JVM-testable): the
 * the plugin only supplies the HTTP transport.
 */
object OpenAiPayloads {

    data class ChatReply(
        val text: String,
        val model: String?,
        val finishReason: String?,
    )

    data class ImageResult(
        val base64: String?,
        val revisedPrompt: String?,
    )

    /** Video-generation request (`POST /videos`, OpenRouter). */
    fun videoJobRequest(
        model: String,
        prompt: String,
        duration: Int? = null,
        resolution: String? = null,
        aspectRatio: String? = null,
        generateAudio: Boolean? = null,
    ): JsonObject = buildJsonObject {
        put("model", model)
        put("prompt", prompt)
        if (duration != null) put("duration", duration)
        if (!resolution.isNullOrBlank()) put("resolution", resolution)
        if (!aspectRatio.isNullOrBlank()) put("aspect_ratio", aspectRatio)
        if (generateAudio != null) put("generate_audio", generateAudio)
    }

    /** Response when submitting the job (`202`: id + polling_url + status). */
    data class VideoSubmit(
        val jobId: String,
        val pollingUrl: String,
        val status: String,
    )

    fun parseVideoSubmit(element: JsonElement): VideoSubmit? {
        val obj = element as? JsonObject ?: return null
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val pollingUrl = obj["polling_url"]?.jsonPrimitive?.contentOrNull ?: return null
        return VideoSubmit(
            jobId = id,
            pollingUrl = pollingUrl,
            status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "pending",
        )
    }

    /** Job state when polling (`GET polling_url`). */
    data class VideoStatus(
        val status: String,
        /** `unsigned_urls[0]` when `completed` (the Bearer is required to download). */
        val videoUrl: String?,
        val error: String?,
    )

    fun parseVideoStatus(element: JsonElement): VideoStatus? {
        val obj = element as? JsonObject ?: return null
        val status = obj["status"]?.jsonPrimitive?.contentOrNull ?: return null
        val urls = obj["unsigned_urls"]?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
            .orEmpty()
        return VideoStatus(
            status = status,
            videoUrl = urls.firstOrNull(),
            error = obj["error"]?.jsonPrimitive?.contentOrNull,
        )
    }

    /**
     * `data:image/png;base64,...` for multimodal vision.
     */
    fun dataUrl(base64: String, mimeType: String = "image/png"): String =
        "data:$mimeType;base64,$base64"

    /**
     * Audio MIME from the base64 magic bytes (MP3/OGG/FLAC/WAV/MP4);
     * unknown falls back to `audio/mp4` (the old hardcode). `openai.speak` and
     * `file-storage.download` return `mimeType`: passing it explicitly is
     * the correct one; this is the safety net (P6).
     */
    fun sniffAudioMime(base64: String): String = when {
        base64.startsWith("SUQz") -> "audio/mpeg"
        base64.startsWith("OGdT") -> "audio/ogg"
        base64.startsWith("ZkxhQw") -> "audio/flac"
        base64.startsWith("UklGR") -> "audio/wav"
        else -> "audio/mp4"
    }

    /** File extension for the transcription multipart. */
    fun audioExtensionFor(mimeType: String): String = when (mimeType.lowercase().substringBefore(';').trim()) {
        "audio/mpeg", "audio/mp3" -> "mp3"
        "audio/ogg" -> "ogg"
        "audio/flac" -> "flac"
        "audio/wav", "audio/x-wav" -> "wav"
        else -> "m4a"
    }

    /**
     * MIME from the base64 magic bytes (JPEG/PNG/GIF/WebP); unknown
     * cae a `image/png`. `camera.toBase64` produce JPEG y `canvas.toBase64`
     * PNG: mislabeling the data-URL makes some providers reject the image
     * proveedores (P6).
     */
    fun sniffImageMime(base64: String): String = when {
        base64.startsWith("/9j/") -> "image/jpeg"
        base64.startsWith("iVBOR") -> "image/png"
        base64.startsWith("R0lGOD") -> "image/gif"
        base64.startsWith("UklGR") -> "image/webp"
        else -> "image/png"
    }

    /** Mensaje system. */
    fun systemMessage(system: String): JsonObject = buildJsonObject {
        put("role", "system")
        put("content", system)
    }

    /** Text-only user message (compact `"content": "..."` form). */
    fun userTextMessage(text: String): JsonObject = buildJsonObject {
        put("role", "user")
        put("content", text)
    }

    /** Mensaje assistant (historial). */
    fun assistantMessage(text: String): JsonObject = buildJsonObject {
        put("role", "assistant")
        put("content", text)
    }

    /**
     * Mensaje user multimodal: array de partes `text` + `image_url`
     * (URL http(s) o data URL base64).
     */
    /**
     * Multimodal user message: text + image and/or video (OpenRouter allows
     * mixing modalities in the same request).
     *
     * - Imagen: `image_url` (URL http(s) o data URL base64).
     * - Video: `video_url` (base64 `data:video/mp4;base64,...` or a URL; e.g.
     *   YouTube for Gemini in AI Studio - see provider limits).
     *   Only models with the `video` input modality.
     */
    fun userMultimodalMessage(
        text: String?,
        imageBase64: String? = null,
        imageUrl: String? = null,
        imageMimeType: String? = null,
        videoBase64: String? = null,
        videoUrl: String? = null,
        videoMimeType: String = "video/mp4",
    ): JsonObject {
        val image = when {
            !imageBase64.isNullOrBlank() ->
                dataUrl(imageBase64, imageMimeType ?: sniffImageMime(imageBase64))
            !imageUrl.isNullOrBlank() -> imageUrl
            else -> null
        }
        val video = when {
            !videoBase64.isNullOrBlank() -> "data:$videoMimeType;base64,$videoBase64"
            !videoUrl.isNullOrBlank() -> videoUrl
            else -> null
        }
        if (image == null && video == null) {
            throw IllegalArgumentException(
                "Multimodal message requires imageBase64, imageUrl, videoBase64 or videoUrl"
            )
        }

        return buildJsonObject {
            put("role", "user")
            putJsonArray("content") {
                if (!text.isNullOrBlank()) {
                    add(buildJsonObject {
                        put("type", "text")
                        put("text", text)
                    })
                }
                if (image != null) {
                    add(buildJsonObject {
                        put("type", "image_url")
                        putJsonObject("image_url") { put("url", image) }
                    })
                }
                if (video != null) {
                    add(buildJsonObject {
                        put("type", "video_url")
                        putJsonObject("video_url") { put("url", video) }
                    })
                }
            }
        }
    }

    /** /chat/completions payload with history. */
    fun chatRequest(
        config: OpenAiConfig,
        messages: List<JsonElement>,
        modelOverride: String? = null,
    ): JsonObject = buildJsonObject {
        put("model", modelOverride?.takeIf { it.isNotBlank() } ?: config.model)
        put("temperature", config.temperature)
        putJsonArray("messages") { messages.forEach { add(it) } }
    }

    /** Text of the first choice; null when the shape is not the expected one. */
    fun parseReply(root: JsonElement): ChatReply? {
        val obj = root as? JsonObject ?: return null
        val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
        val message = choice["message"]?.jsonObject ?: return null
        val text = when (val content = message["content"]) {
            is JsonPrimitive -> content.contentOrNull
            is JsonArray -> content.mapNotNull { part ->
                (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
            }.joinToString("").takeIf { it.isNotEmpty() }
            else -> null
        } ?: return null
        return ChatReply(
            text = text,
            model = obj["model"]?.jsonPrimitive?.contentOrNull,
            finishReason = choice["finish_reason"]?.jsonPrimitive?.contentOrNull,
        )
    }

    /** Provider error message (`error.message`), when present. */
    fun parseError(body: String): String? = try {
        val root = Json.parseToJsonElement(body)
        (root as? JsonObject)?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
    } catch (_: Exception) {
        null
    }

    /** Limits the history to the last [maxHistory] messages (non-system). */
    fun trimHistory(history: MutableList<JsonObject>, maxHistory: Int) {
        val excess = history.size - maxHistory
        if (excess > 0) {
            repeat(excess) { history.removeAt(0) }
        }
    }

    // ─── Audio ───────────────────────────────────────────────────────────

    fun speechRequest(text: String, model: String, voice: String, format: String): JsonObject =
        buildJsonObject {
            put("model", model)
            put("input", text)
            put("voice", voice)
            put("response_format", format)
        }

    fun parseTranscription(root: JsonElement): String? =
        (root as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull

    // ─── Imagen ──────────────────────────────────────────────────────────

    fun imageRequest(prompt: String, model: String, size: String?, count: Int): JsonObject =
        buildJsonObject {
            put("model", model)
            put("prompt", prompt)
            put("n", count)
            if (!size.isNullOrBlank()) put("size", size)
            // Proveedores OpenAI-compatibles aceptan b64_json; gpt-image-1 lo
            // returns by default (ignores the field).
            put("response_format", "b64_json")
        }

    fun parseImage(root: JsonElement): ImageResult {
        val data = (root as? JsonObject)?.get("data")?.jsonArray?.firstOrNull()?.jsonObject
            ?: return ImageResult(null, null)
        return ImageResult(
            base64 = data["b64_json"]?.jsonPrimitive?.contentOrNull,
            revisedPrompt = data["revised_prompt"]?.jsonPrimitive?.contentOrNull
                ?: data["revisedPrompt"]?.jsonPrimitive?.contentOrNull,
        )
    }
}
