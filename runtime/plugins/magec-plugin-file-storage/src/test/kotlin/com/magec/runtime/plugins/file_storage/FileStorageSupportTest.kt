package com.magec.runtime.plugins.file_storage

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FileStorageSupportTest {

    @Test
    fun `safe names pass`() {
        assertEquals("informe.pdf", FileStorageSupport.sanitizeName("informe.pdf").getOrThrow())
        assertEquals("foto 1.jpg", FileStorageSupport.sanitizeName("  foto 1.jpg  ").getOrThrow())
        assertEquals("datos-2026.csv", FileStorageSupport.sanitizeName("datos-2026.csv").getOrThrow())
    }

    @Test
    fun `path traversal and reserved names are rejected`() {
        assertTrue(FileStorageSupport.sanitizeName("../../etc/passwd").isFailure)
        assertTrue(FileStorageSupport.sanitizeName("a/b.txt").isFailure)
        assertTrue(FileStorageSupport.sanitizeName("a\\b.txt").isFailure)
        assertTrue(FileStorageSupport.sanitizeName("..").isFailure)
        assertTrue(FileStorageSupport.sanitizeName(".").isFailure)
        assertTrue(FileStorageSupport.sanitizeName("").isFailure)
        assertTrue(FileStorageSupport.sanitizeName(null).isFailure)
        assertTrue(FileStorageSupport.sanitizeName("a".repeat(FileStorageSupport.MAX_NAME_LENGTH + 1)).isFailure)
    }

    @Test
    fun `reserved characters are rejected with the list`() {
        val result = FileStorageSupport.sanitizeName("nota:final?.txt")
        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()!!.message!!
        assertTrue(message.contains(":"), "got: $message")
        assertTrue(message.contains("?"), "got: $message")
    }

    @Test
    fun `default name comes from the source without query or fragment`() {
        assertEquals("video.mp4", FileStorageSupport.nameFromSource("https://cdn.example.com/a/video.mp4?token=1#t"))
        assertEquals("doc.pdf", FileStorageSupport.nameFromSource("/sdcard/Documents/doc.pdf"))
        assertEquals("doc.pdf", FileStorageSupport.nameFromSource("content://media/external/file/doc.pdf"))
        assertEquals("fichero", FileStorageSupport.nameFromSource("https://x.com/"))
    }

    @Test
    fun `mime types cover common formats with a binary default`() {
        assertEquals("application/pdf", FileStorageSupport.mimeFor("a.PDF"))
        assertEquals("image/jpeg", FileStorageSupport.mimeFor("foto.jpg"))
        assertEquals("application/json", FileStorageSupport.mimeFor("datos.json"))
        assertEquals("audio/mpeg", FileStorageSupport.mimeFor("cancion.mp3"))
        assertEquals("application/octet-stream", FileStorageSupport.mimeFor("binario.xyz"))
        assertEquals("application/octet-stream", FileStorageSupport.mimeFor("sinextension"))
    }

    @Test
    fun `size formatting uses binary units`() {
        assertEquals("512 B", FileStorageSupport.formatSize(512))
        assertEquals("2.0 KB", FileStorageSupport.formatSize(2048))
        assertEquals("1.5 MB", FileStorageSupport.formatSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `list codec round-trips`() {
        val files = listOf(
            StoredFileInfo("a.txt", 12, 1000, "text/plain"),
            StoredFileInfo("b.pdf", 2048, 2000, "application/pdf"),
        )
        assertEquals(files, FileStorageCodec.decode(FileStorageCodec.encode(files)))
        assertEquals(emptyList<StoredFileInfo>(), FileStorageCodec.decode(null))
    }
}
