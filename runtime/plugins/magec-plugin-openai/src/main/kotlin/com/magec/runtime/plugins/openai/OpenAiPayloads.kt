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
 * Construcción/parseo de payloads OpenAI. Lógica pura (JVM-testable): el
 * plugin solo aporta el transporte HTTP.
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

    /** Petición de generación de vídeo (`POST /videos`, OpenRouter). */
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

    /** Respuesta al enviar el trabajo (`202`: id + polling_url + status). */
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

    /** Estado del trabajo al sondear (`GET polling_url`). */
    data class VideoStatus(
        val status: String,
        /** `unsigned_urls[0]` cuando `completed` (requiere el Bearer para descargar). */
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
     * `data:image/png;base64,...` para visión multimodal.
     */
    fun dataUrl(base64: String, mimeType: String = "image/png"): String =
        "data:$mimeType;base64,$base64"

    /**
     * MIME de audio según magic bytes del base64 (MP3/OGG/FLAC/WAV/MP4);
     * desconocido cae a `audio/mp4` (el viejo hardcode). `openai.speak` y
     * `file-storage.download` devuelven `mimeType`: pasarlo explícitamente es
     * lo correcto; esto es la red de seguridad (P6).
     */
    fun sniffAudioMime(base64: String): String = when {
        base64.startsWith("SUQz") -> "audio/mpeg"
        base64.startsWith("OGdT") -> "audio/ogg"
        base64.startsWith("ZkxhQw") -> "audio/flac"
        base64.startsWith("UklGR") -> "audio/wav"
        else -> "audio/mp4"
    }

    /** Extensión de fichero para el multipart de transcripción. */
    fun audioExtensionFor(mimeType: String): String = when (mimeType.lowercase().substringBefore(';').trim()) {
        "audio/mpeg", "audio/mp3" -> "mp3"
        "audio/ogg" -> "ogg"
        "audio/flac" -> "flac"
        "audio/wav", "audio/x-wav" -> "wav"
        else -> "m4a"
    }

    /**
     * MIME según los magic bytes del base64 (JPEG/PNG/GIF/WebP); desconocido
     * cae a `image/png`. `camera.toBase64` produce JPEG y `canvas.toBase64`
     * PNG: etiquetar mal la data-URL hace rechazar la imagen en algunos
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

    /** Mensaje user de solo texto (forma compacta "content": "..." ). */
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
     * Mensaje user multimodal: texto + imagen y/o vídeo (OpenRouter permite
     * mezclar modalidades en la misma petición).
     *
     * - Imagen: `image_url` (URL http(s) o data URL base64).
     * - Vídeo: `video_url` (base64 `data:video/mp4;base64,…` o URL; p. ej.
     *   YouTube para Gemini en AI Studio — ver límites del proveedor).
     *   Solo modelos con modalidad de entrada `video`.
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

    /** Payload de /chat/completions con historial. */
    fun chatRequest(
        config: OpenAiConfig,
        messages: List<JsonElement>,
        modelOverride: String? = null,
    ): JsonObject = buildJsonObject {
        put("model", modelOverride?.takeIf { it.isNotBlank() } ?: config.model)
        put("temperature", config.temperature)
        putJsonArray("messages") { messages.forEach { add(it) } }
    }

    /** Texto de la primera elección; null si la forma no es la esperada. */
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

    /** Mensaje de error del proveedor (`error.message`), si existe. */
    fun parseError(body: String): String? = try {
        val root = Json.parseToJsonElement(body)
        (root as? JsonObject)?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
    } catch (_: Exception) {
        null
    }

    /** Limita el historial a los últimos [maxHistory] mensajes (no-system). */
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
            // devuelve por defecto (ignora el campo).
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
