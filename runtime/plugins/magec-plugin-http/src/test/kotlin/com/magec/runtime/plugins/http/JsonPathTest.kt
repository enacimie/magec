package com.magec.runtime.plugins.http

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class JsonPathTest {

    private val json = Json.parseToJsonElement(
        """
        {
          "url": "https://cdn.example.com/img.png",
          "count": 3,
          "ok": true,
          "nested": {"a": [{"b": "deep"}, {"c": 7}]},
          "list": ["x", "y", "z"]
        }
        """.trimIndent()
    )

    @Test
    fun `root path returns whole document`() {
        assertEquals(json, JsonPath.extract(json, "$"))
        assertEquals(json, JsonPath.extract(json, ""))
    }

    @Test
    fun `extracts simple field`() {
        assertEquals("https://cdn.example.com/img.png", JsonPath.scalar(JsonPath.extract(json, "$.url")))
        assertEquals("3", JsonPath.scalar(JsonPath.extract(json, "$.count")))
        assertEquals("true", JsonPath.scalar(JsonPath.extract(json, "$.ok")))
    }

    @Test
    fun `extracts nested field through arrays`() {
        assertEquals("deep", JsonPath.scalar(JsonPath.extract(json, "$.nested.a[0].b")))
        assertEquals("7", JsonPath.scalar(JsonPath.extract(json, "$.nested.a[1].c")))
        assertEquals("z", JsonPath.scalar(JsonPath.extract(json, "$.list[2]")))
    }

    @Test
    fun `missing paths return null`() {
        assertNull(JsonPath.extract(json, "$.nope"))
        assertNull(JsonPath.extract(json, "$.nested.a[5].b"))
        assertNull(JsonPath.extract(json, "$.url.deeper"))
    }

    @Test
    fun `non-primitive nodes serialize as json`() {
        val node = JsonPath.extract(json, "$.nested")
        assertEquals("""{"a":[{"b":"deep"},{"c":7}]}""", JsonPath.scalar(node))
    }

    @Test
    fun `tokenize handles fields and indexes`() {
        assertEquals(
            listOf(JsonPath.Token.Field("a"), JsonPath.Token.Field("b"), JsonPath.Token.Index(0), JsonPath.Token.Field("c")),
            JsonPath.tokenize("a.b[0].c"),
        )
    }

    @Test
    fun `invalid paths fail loudly`() {
        assertThrows(IllegalArgumentException::class.java) { JsonPath.extract(json, "url") }
        assertThrows(IllegalArgumentException::class.java) { JsonPath.extract(json, "$.a[x]") }
        assertThrows(IllegalArgumentException::class.java) { JsonPath.extract(json, "$.a[0") }
    }

    @Test
    fun `extractFromText parses and errors on invalid json`() {
        assertEquals("42", JsonPath.scalar(JsonPath.extractFromText("""{"v":42}""", "$.v")))
        assertThrows(IllegalArgumentException::class.java) {
            JsonPath.extractFromText("not json", "$.v")
        }
    }
}

class HttpSupportTest {

    @Test
    fun `absolute urls are kept`() {
        assertEquals(
            "https://api.example.com/x",
            HttpSupport.resolveUrl("https://base.example.com", "https://api.example.com/x"),
        )
        assertEquals(
            "http://local.dev/x",
            HttpSupport.resolveUrl("", "http://local.dev/x"),
        )
    }

    @Test
    fun `relative urls resolve against base`() {
        assertEquals("https://api.example.com/v1/x", HttpSupport.resolveUrl("https://api.example.com/v1", "x"))
        assertEquals("https://api.example.com/v1/x", HttpSupport.resolveUrl("https://api.example.com/v1/", "/x"))
    }

    @Test
    fun `relative url without base is returned for a clear client error`() {
        assertEquals("x", HttpSupport.resolveUrl("", "x"))
        assertEquals("x", HttpSupport.resolveUrl("   ", "x"))
    }

    @Test
    fun `supported only for http and https`() {
        assertEquals(true, HttpSupport.isSupported("https://a"))
        assertEquals(true, HttpSupport.isSupported("http://a"))
        assertEquals(false, HttpSupport.isSupported("file:///etc/passwd"))
        assertEquals(false, HttpSupport.isSupported("ftp://a"))
    }

    @Test
    fun `config clamps timeout and retries`() {
        assertEquals(30_000, HttpConfig.from(emptyMap()).timeoutMs)
        assertEquals(1_000, HttpConfig.from(mapOf("timeoutMs" to "10")).timeoutMs)
        assertEquals(120_000, HttpConfig.from(mapOf("timeoutMs" to "999999")).timeoutMs)
        assertEquals(0, HttpConfig.from(mapOf("retries" to "-3")).retries)
        assertEquals(5, HttpConfig.from(mapOf("retries" to "50")).retries)
        assertEquals("https://api.dev", HttpConfig.from(mapOf("baseUrl" to "https://api.dev")).baseUrl)
    }
}
