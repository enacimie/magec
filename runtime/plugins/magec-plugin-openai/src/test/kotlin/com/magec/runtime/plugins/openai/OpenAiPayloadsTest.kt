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
}
