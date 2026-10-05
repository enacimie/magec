package com.magec.cli.sdk

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class EnvFileTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `parses simple pairs and ignores comments and blanks`() {
        val parsed = EnvFile.parse(
            """
            # comentario
            OPENAI_API_KEY=sk-abc123

              OTHER = value

            # otra nota
            """.trimIndent()
        )
        assertEquals(mapOf("OPENAI_API_KEY" to "sk-abc123", "OTHER" to "value"), parsed)
    }

    @Test
    fun `strips surrounding quotes but keeps inner characters`() {
        val parsed = EnvFile.parse(
            """
            A="quoted value"
            B='single'
            C=with "inner" quotes
            D=value=with=equals
            """.trimIndent()
        )
        assertEquals("quoted value", parsed["A"])
        assertEquals("single", parsed["B"])
        assertEquals("with \"inner\" quotes", parsed["C"])
        assertEquals("value=with=equals", parsed["D"])
    }

    @Test
    fun `malformed lines fail with their line number`() {
        val error = runCatching { EnvFile.parse("OK=1\nthis is not a pair") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error!!.message!!.contains("line 2"))
    }

    @Test
    fun `invalid names fail loudly`() {
        val error = runCatching { EnvFile.parse("2BAD=x") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `resolve reads dotenv first and reports all missing names`() {
        java.io.File(tempDir.toFile(), ".env.local").writeText("A=1\nB=2\n")

        val ok = EnvFile.resolve(tempDir.toFile(), listOf("A", "B"))
        assertEquals(mapOf("A" to "1", "B" to "2"), ok.getOrNull())

        val missing = EnvFile.resolve(tempDir.toFile(), listOf("A", "NOPE_1", "NOPE_2"))
        val error = missing.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error!!.message!!.contains("NOPE_1"))
        assertTrue(error.message!!.contains("NOPE_2"))
    }

    @Test
    fun `resolve falls back to process environment`() {
        // PATH existe en cualquier entorno de build razonable.
        val resolved = EnvFile.resolve(tempDir.toFile(), listOf("PATH"))
        assertTrue(resolved.isSuccess)
        assertFalse(resolved.getOrThrow()["PATH"].isNullOrEmpty())
    }
}
