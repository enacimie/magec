package com.magec.runtime.form

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Lógica pura de nombres de fichero persistido (T27): sin Android, sobre
 * [FormMedia.destFileName] (el resto de `FormMedia` necesita Context).
 */
class FormMediaTest {

    @Test
    fun `dest name preserves the readable base`() {
        assertEquals("a1b2c3d4-Informe 2026.pdf", FormMedia.destFileName("Informe 2026.pdf", "pdf", "a1b2c3d4"))
        assertEquals("a1b2c3d4-notas.txt", FormMedia.destFileName("notas", "txt", "a1b2c3d4"))
    }

    @Test
    fun `dest name sanitizes separators and weird chars`() {
        val name = FormMedia.destFileName("../../etc/passwd", "sh", "tok12345")
        assertTrue("/" !in name, "path separators must not survive: $name")
        assertTrue(name.startsWith("tok12345-"), name)

        val unicode = FormMedia.destFileName("foto|navidad?.jpg", "jpg", "tok12345")
        assertTrue("|" !in unicode && "?" !in unicode, "unsafe chars must be replaced: $unicode")
    }

    @Test
    fun `dest name falls back and bounds length`() {
        assertEquals("tok-archivo.bin", FormMedia.destFileName("", "bin", "tok"))
        assertEquals("tok-a.b.c.pdf", FormMedia.destFileName("a.b.c.pdf", "pdf", "tok"))
        val long = FormMedia.destFileName("x".repeat(300), "pdf", "tok")
        assertEquals("tok-" + "x".repeat(48) + ".pdf", long, "base must be capped at 48")
    }
}
