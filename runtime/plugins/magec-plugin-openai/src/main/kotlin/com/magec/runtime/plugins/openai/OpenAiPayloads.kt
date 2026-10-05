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

    /** `data:image/png;base64,...` para visión multimodal. */
    fun dataUrl(base64: String, mimeType: String = "image/png"): String =
        "data:$mimeType;base64,$base64"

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
    fun userMultimodalMessage(
        text: String?,
        imageBase64: String? = null,
        imageUrl: String? = null,
        imageMimeType: String = "image/png",
    ): JsonObject {
        val image = when {
            !imageBase64.isNullOrBlank() -> dataUrl(imageBase64, imageMimeType)
            !imageUrl.isNullOrBlank() -> imageUrl
            else -> null
        } ?: throw IllegalArgumentException("Multimodal message requires imageBase64 or imageUrl")

        return buildJsonObject {
            put("role", "user")
            putJsonArray("content") {
                if (!text.isNullOrBlank()) {
                    add(buildJsonObject {
                        put("type", "text")
                        put("text", text)
                    })
                }
                add(buildJsonObject {
                    put("type", "image_url")
                    putJsonObject("image_url") { put("url", image) }
                })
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
