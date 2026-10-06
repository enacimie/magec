package com.magec.runtime.plugins.openai

/**
 * Configuración validada del plugin OpenAI-compatible.
 *
 * `baseUrl` permite apuntar a OpenRouter, Groq, Ollama, vLLM, LM Studio, etc.
 * (todos hablan el esquema OpenAI de /chat/completions).
 */
data class OpenAiConfig(
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val model: String = "gpt-4o-mini",
    val system: String = "",
    val temperature: Double = 1.0,
    val maxHistory: Int = 20,
    val transcribeModel: String = "whisper-1",
    val ttsModel: String = "tts-1",
    val ttsVoice: String = "alloy",
    val imageModel: String = "gpt-image-1",
    val videoModel: String = "google/veo-3.1",
) {
    val chatEndpoint: String get() = "$baseUrl/chat/completions"
    val transcriptionsEndpoint: String get() = "$baseUrl/audio/transcriptions"
    val speechEndpoint: String get() = "$baseUrl/audio/speech"
    val imagesEndpoint: String get() = "$baseUrl/images/generations"
    /**
     * Endpoint de generación de vídeo (`POST/GET /videos`). Solo existe en
     * OpenRouter: contra OpenAI/Ollama devuelve 404 y el error se propaga
     * tal cual (nunca éxito falso).
     */
    val videosEndpoint: String get() = "$baseUrl/videos"

    companion object {
        fun from(config: Map<String, String>): OpenAiConfig = OpenAiConfig(
            baseUrl = config["baseUrl"]?.trim().orEmpty().ifBlank { "https://api.openai.com/v1" }
                .trimEnd('/'),
            apiKey = config["apiKey"]?.trim().orEmpty(),
            model = config["model"]?.trim().orEmpty().ifBlank { "gpt-4o-mini" },
            system = config["system"]?.trim().orEmpty(),
            temperature = (config["temperature"]?.trim()?.toDoubleOrNull() ?: 1.0).coerceIn(0.0, 2.0),
            maxHistory = (config["maxHistory"]?.trim()?.toIntOrNull() ?: 20).coerceIn(0, 100),
            transcribeModel = config["transcribeModel"]?.trim().orEmpty().ifBlank { "whisper-1" },
            ttsModel = config["ttsModel"]?.trim().orEmpty().ifBlank { "tts-1" },
            ttsVoice = config["ttsVoice"]?.trim().orEmpty().ifBlank { "alloy" },
            imageModel = config["imageModel"]?.trim().orEmpty().ifBlank { "gpt-image-1" },
            videoModel = config["videoModel"]?.trim().orEmpty().ifBlank { "google/veo-3.1" },
        )
    }
}
