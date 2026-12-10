package com.magec.runtime.plugins.openai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OpenAiConfigTest {

    @Test
    fun `defaults target openai`() {
        val config = OpenAiConfig.from(emptyMap())
        assertEquals("https://api.openai.com/v1", config.baseUrl)
        assertEquals("gpt-4o-mini", config.model)
        assertEquals("https://api.openai.com/v1/chat/completions", config.chatEndpoint)
        assertEquals("https://api.openai.com/v1/audio/transcriptions", config.transcriptionsEndpoint)
        assertEquals("https://api.openai.com/v1/audio/speech", config.speechEndpoint)
        assertEquals("https://api.openai.com/v1/images/generations", config.imagesEndpoint)
    }

    @Test
    fun `openrouter style base url is supported`() {
        val config = OpenAiConfig.from(
            mapOf(
                "baseUrl" to "https://openrouter.ai/api/v1/",
                "model" to "openai/gpt-4o",
                "apiKey" to "sk-or-123",
            )
        )
        assertEquals("https://openrouter.ai/api/v1", config.baseUrl)
        assertEquals("https://openrouter.ai/api/v1/chat/completions", config.chatEndpoint)
        assertEquals("openai/gpt-4o", config.model)
        assertEquals("sk-or-123", config.apiKey)
    }

    @Test
    fun `temperature and history are clamped`() {
        assertEquals(0.0, OpenAiConfig.from(mapOf("temperature" to "-5")).temperature)
        assertEquals(2.0, OpenAiConfig.from(mapOf("temperature" to "9")).temperature)
        assertEquals(0, OpenAiConfig.from(mapOf("maxHistory" to "-1")).maxHistory)
        assertEquals(100, OpenAiConfig.from(mapOf("maxHistory" to "500")).maxHistory)
    }
}

class OpenAiPayloadsTest {

    private val config = OpenAiConfig(model = "gpt-test")

    @Test
    fun `data url wraps base64`() {
        assertEquals("data:image/png;base64,AAA", OpenAiPayloads.dataUrl("AAA"))
        assertEquals("data:image/jpeg;base64,AAA", OpenAiPayloads.dataUrl("AAA", "image/jpeg"))
    }

    // P6: sniff de magic bytes (camera entrega JPEG, canvas PNG, speak MP3…).
    @Test
    fun `image mime sniffing detects jpeg png and falls back to png`() {
        assertEquals("image/jpeg", OpenAiPayloads.sniffImageMime("/9j/4AAQSkZJRgABAQ"))
        assertEquals("image/png", OpenAiPayloads.sniffImageMime("iVBORw0KGgoAAAANSUhEUg"))
        assertEquals("image/gif", OpenAiPayloads.sniffImageMime("R0lGODlhAQABAIAA"))
        assertEquals("image/webp", OpenAiPayloads.sniffImageMime("UklGRhoAAABXRUJQV"))
        assertEquals("image/png", OpenAiPayloads.sniffImageMime("QUJD"))
        // Un JPEG real de cámara no debe viajar etiquetado como PNG.
        val message = OpenAiPayloads.userMultimodalMessage(text = null, imageBase64 = "/9j/4AAQ")
        assertTrue(
            message.toString().contains("data:image/jpeg;base64,/9j/4AAQ"),
            "jpeg must be sniffed into the data url — got: $message",
        )
    }

    @Test
    fun `audio mime sniffing and multipart extension`() {
        assertEquals("audio/mpeg", OpenAiPayloads.sniffAudioMime("SUQzBAAAAAA"))
        assertEquals("audio/ogg", OpenAiPayloads.sniffAudioMime("OGdTAAAAAA"))
        assertEquals("audio/flac", OpenAiPayloads.sniffAudioMime("ZkxhQwAAACQ"))
        assertEquals("audio/wav", OpenAiPayloads.sniffAudioMime("UklGRiQAAABXQVZF"))
        assertEquals("audio/mp4", OpenAiPayloads.sniffAudioMime("AAAAHGZ0eXBNNFYg"))
        assertEquals("mp3", OpenAiPayloads.audioExtensionFor("audio/mpeg"))
        assertEquals("m4a", OpenAiPayloads.audioExtensionFor("audio/mp4"))
        assertEquals("wav", OpenAiPayloads.audioExtensionFor("audio/wav"))
    }

    @Test
    fun `chat request carries model, temperature and messages`() {
        val request = OpenAiPayloads.chatRequest(
            config.copy(temperature = 0.3),
            listOf(
                OpenAiPayloads.systemMessage("sé breve"),
                OpenAiPayloads.userTextMessage("hola"),
            ),
        )
        assertEquals("gpt-test", request["model"]?.jsonPrimitive?.content)
        assertEquals(0.3, request["temperature"]?.jsonPrimitive?.content?.toDouble())
        val messages = request["messages"]!!.jsonArray
        assertEquals(2, messages.size)
        assertEquals("system", messages[0].jsonObject["role"]?.jsonPrimitive?.content)
        assertEquals("hola", messages[1].jsonObject["content"]?.jsonPrimitive?.content)
    }

    @Test
    fun `model override wins`() {
        val request = OpenAiPayloads.chatRequest(config, listOf(), modelOverride = "otro/modelo")
        assertEquals("otro/modelo", request["model"]?.jsonPrimitive?.content)
    }

    @Test
    fun `multimodal message with base64 builds data url part`() {
        val message = OpenAiPayloads.userMultimodalMessage(text = "¿qué ves?", imageBase64 = "QUJD")
        val content = message["content"]!!.jsonArray
        assertEquals(2, content.size)
        assertEquals("text", content[0].jsonObject["type"]?.jsonPrimitive?.content)
        val imageUrl = content[1].jsonObject["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content
        assertEquals("data:image/png;base64,QUJD", imageUrl)
    }

    @Test
    fun `multimodal message with http url keeps it`() {
        val message = OpenAiPayloads.userMultimodalMessage(text = null, imageUrl = "https://img/x.png")
        val content = message["content"]!!.jsonArray
        assertEquals(1, content.size, "no text part when text is blank")
        assertEquals(
            "https://img/x.png",
            content[0].jsonObject["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `multimodal without image fails loudly`() {
        assertThrows(IllegalArgumentException::class.java) {
            OpenAiPayloads.userMultimodalMessage(text = "hola", imageBase64 = null, imageUrl = null)
        }
    }

    @Test
    fun `parse reply reads content and finish reason`() {
        val reply = OpenAiPayloads.parseReply(
            Json.parseToJsonElement(
                """
                {"model":"m","choices":[{"message":{"role":"assistant","content":"hola"},"finish_reason":"stop"}]}
                """.trimIndent()
            )
        )
        assertEquals("hola", reply?.text)
        assertEquals("m", reply?.model)
        assertEquals("stop", reply?.finishReason)
    }

    @Test
    fun `parse reply supports content parts array`() {
        val reply = OpenAiPayloads.parseReply(
            Json.parseToJsonElement(
                """{"choices":[{"message":{"content":[{"type":"text","text":"par"},{"type":"text","text":"te"}]}}]}"""
            )
        )
        assertEquals("parte", reply?.text)
    }

    @Test
    fun `parse reply returns null on unexpected shape`() {
        assertNull(OpenAiPayloads.parseReply(Json.parseToJsonElement("""{"nope":1}""")))
    }

    @Test
    fun `parse error extracts provider message`() {
        val message = OpenAiPayloads.parseError(
            """{"error":{"message":"Invalid API key","type":"auth"}}"""
        )
        assertEquals("Invalid API key", message)
        assertNull(OpenAiPayloads.parseError("not json"))
    }

    @Test
    fun `history trims oldest messages first`() {
        val history = ArrayDeque<Int>()
        val messages = mutableListOf(
            OpenAiPayloads.userTextMessage("1"),
            OpenAiPayloads.assistantMessage("2"),
            OpenAiPayloads.userTextMessage("3"),
            OpenAiPayloads.assistantMessage("4"),
        )
        OpenAiPayloads.trimHistory(messages, 2)
        assertEquals(2, messages.size)
        assertEquals("3", messages[0].jsonObject["content"]?.jsonPrimitive?.content)

        // Sin exceso no toca nada.
        OpenAiPayloads.trimHistory(messages, 10)
        assertEquals(2, messages.size)
        history.clear()
    }

    @Test
    fun `speech request includes voice and format`() {
        val request = OpenAiPayloads.speechRequest("hola", "tts-1", "nova", "opus")
        assertEquals("hola", request["input"]?.jsonPrimitive?.content)
        assertEquals("nova", request["voice"]?.jsonPrimitive?.content)
        assertEquals("opus", request["response_format"]?.jsonPrimitive?.content)
    }

    @Test
    fun `transcription parses text`() {
        assertEquals("hola mundo", OpenAiPayloads.parseTranscription(Json.parseToJsonElement("""{"text":"hola mundo"}""")))
        assertNull(OpenAiPayloads.parseTranscription(Json.parseToJsonElement("""{"nope":1}""")))
    }

    @Test
    fun `image request asks for b64 json`() {
        val request = OpenAiPayloads.imageRequest("un gato", "gpt-image-1", size = "1024x1024", count = 2)
        assertEquals("b64_json", request["response_format"]?.jsonPrimitive?.content)
        assertEquals("1024x1024", request["size"]?.jsonPrimitive?.content)
        assertEquals(2, request["n"]?.jsonPrimitive?.content?.toInt())
    }

    @Test
    fun `image response parses b64 and revised prompt`() {
        val result = OpenAiPayloads.parseImage(
            Json.parseToJsonElement("""{"data":[{"b64_json":"QUJD","revised_prompt":"un gato gris"}]}""")
        )
        assertEquals("QUJD", result.base64)
        assertEquals("un gato gris", result.revisedPrompt)
    }

    @Test
    fun `image response without data is empty`() {
        val result = OpenAiPayloads.parseImage(Json.parseToJsonElement("""{}"""))
        assertNull(result.base64)
        assertTrue(result.revisedPrompt == null)
    }

    @Test
    fun `multimodal message with video emits video_url part`() {
        val message = OpenAiPayloads.userMultimodalMessage(
            text = "Describe este vídeo",
            videoBase64 = "AAAA",
            videoMimeType = "video/mp4",
        )
        val content = message["content"]!!.jsonArray
        assertEquals(2, content.size)
        assertEquals("text", content[0].jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("video_url", content[1].jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals(
            "data:video/mp4;base64,AAAA",
            content[1].jsonObject["video_url"]!!.jsonObject["url"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `multimodal message accepts video url`() {
        val message = OpenAiPayloads.userMultimodalMessage(
            text = null,
            videoUrl = "https://www.youtube.com/watch?v=abc",
        )
        val content = message["content"]!!.jsonArray
        assertEquals(1, content.size)
        assertEquals(
            "https://www.youtube.com/watch?v=abc",
            content[0].jsonObject["video_url"]!!.jsonObject["url"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `multimodal message mixes image and video`() {
        val message = OpenAiPayloads.userMultimodalMessage(
            text = "Compara",
            imageUrl = "https://example.com/foto.jpg",
            videoUrl = "https://example.com/clip.mp4",
        )
        val types = message["content"]!!.jsonArray.map { it.jsonObject["type"]!!.jsonPrimitive.content }
        assertEquals(listOf("text", "image_url", "video_url"), types)
    }

    @Test
    fun `multimodal message without media throws`() {
        assertThrows(IllegalArgumentException::class.java) {
            OpenAiPayloads.userMultimodalMessage(text = "hola")
        }
    }

    @Test
    fun `video job request carries generation params`() {
        val request = OpenAiPayloads.videoJobRequest(
            model = "google/veo-3.1",
            prompt = "Un perro en la playa",
            duration = 8,
            resolution = "1080p",
            aspectRatio = "16:9",
            generateAudio = true,
        )
        assertEquals("google/veo-3.1", request["model"]!!.jsonPrimitive.content)
        assertEquals("Un perro en la playa", request["prompt"]!!.jsonPrimitive.content)
        assertEquals(8, request["duration"]!!.jsonPrimitive.content.toInt())
        assertEquals("1080p", request["resolution"]!!.jsonPrimitive.content)
        assertEquals("16:9", request["aspect_ratio"]!!.jsonPrimitive.content)
        assertEquals("true", request["generate_audio"]!!.jsonPrimitive.content)
    }

    @Test
    fun `video submit parses doc-shaped response`() {
        val submit = OpenAiPayloads.parseVideoSubmit(
            Json.parseToJsonElement(
                """{"id":"abc123","polling_url":"https://openrouter.ai/api/v1/videos/abc123","status":"pending"}"""
            )
        )!!
        assertEquals("abc123", submit.jobId)
        assertEquals("https://openrouter.ai/api/v1/videos/abc123", submit.pollingUrl)
        assertEquals("pending", submit.status)
    }

    @Test
    fun `video status parses completed with content url`() {
        val status = OpenAiPayloads.parseVideoStatus(
            Json.parseToJsonElement(
                """{"id":"abc123","status":"completed","unsigned_urls":["https://openrouter.ai/api/v1/videos/abc123/content?index=0"]}"""
            )
        )!!
        assertEquals("completed", status.status)
        assertEquals("https://openrouter.ai/api/v1/videos/abc123/content?index=0", status.videoUrl)
        assertNull(status.error)
    }

    @Test
    fun `video status parses failure with provider error`() {
        val status = OpenAiPayloads.parseVideoStatus(
            Json.parseToJsonElement("""{"id":"abc123","status":"failed","error":"Content policy violation"}""")
        )!!
        assertEquals("failed", status.status)
        assertNull(status.videoUrl)
        assertEquals("Content policy violation", status.error)
    }
}
