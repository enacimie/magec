package com.magec.runtime.plugins.camera

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class CameraSupportTest {

    @Test
    fun `sample size is the largest power of two that keeps the target`() {
        assertEquals(2, CameraSupport.sampleSize(4000, 3000, 1000))
        assertEquals(1, CameraSupport.sampleSize(1000, 1000, 1000))
        assertEquals(4, CameraSupport.sampleSize(4000, 3000, 700))
        assertEquals(256, CameraSupport.sampleSize(4096, 4096, 16))
        assertEquals(1, CameraSupport.sampleSize(10, 10, 100), "small images are never upscaled")
    }

    @Test
    fun `sample size rejects invalid input`() {
        assertThrows(IllegalArgumentException::class.java) { CameraSupport.sampleSize(0, 100, 10) }
        assertThrows(IllegalArgumentException::class.java) { CameraSupport.sampleSize(100, 100, 0) }
    }

    @Test
    fun `scaled size preserves aspect ratio and never upscales`() {
        assertEquals(1000 to 750, CameraSupport.scaledSize(4000, 3000, 1000))
        assertEquals(250 to 500, CameraSupport.scaledSize(1000, 2000, 500))
        assertEquals(800 to 600, CameraSupport.scaledSize(800, 600, 1000))
        assertEquals(1 to 1, CameraSupport.scaledSize(3000, 1, 1), "degenerate aspect ratios stay at least 1px")
    }

    @Test
    fun `mime type is derived from the extension with a jpeg default`() {
        assertEquals("image/png", CameraSupport.mimeFor("foto.PNG"))
        assertEquals("image/webp", CameraSupport.mimeFor("/a/b/imagen.webp"))
        assertEquals("image/heic", CameraSupport.mimeFor("photo.heic"))
        assertEquals("image/jpeg", CameraSupport.mimeFor("photo.jpeg"))
        assertEquals("image/jpeg", CameraSupport.mimeFor("sinextension"))
        assertEquals("image/jpeg", CameraSupport.mimeFor(null))
        assertEquals("png", CameraSupport.extensionFor("image/png"))
        assertEquals("jpg", CameraSupport.extensionFor("image/jpeg"))
    }

    @Test
    fun `base64 length matches the padding formula`() {
        assertEquals(0, CameraSupport.base64Length(0))
        assertEquals(4, CameraSupport.base64Length(3))
        assertEquals(8, CameraSupport.base64Length(4))
        assertEquals(4, CameraSupport.base64Length(1))
    }

    @Test
    fun `human readable sizes use binary units`() {
        assertEquals("512 B", CameraSupport.humanBytes(512))
        assertEquals("2.0 KB", CameraSupport.humanBytes(2048))
        assertEquals("5.0 MB", CameraSupport.humanBytes(5L * 1024 * 1024))
        assertEquals("3.00 GB", CameraSupport.humanBytes(3L * 1024 * 1024 * 1024))
    }

    @Test
    fun `int params accept strings and numbers and clamp`() {
        assertEquals(512, CameraSupport.intParam("512", 768, CameraSupport.MAX_SIZE_RANGE))
        assertEquals(512, CameraSupport.intParam(512, 768, CameraSupport.MAX_SIZE_RANGE))
        assertEquals(768, CameraSupport.intParam("grande", 768, CameraSupport.MAX_SIZE_RANGE))
        assertEquals(768, CameraSupport.intParam(null, 768, CameraSupport.MAX_SIZE_RANGE))
        assertEquals(CameraSupport.MAX_SIZE_RANGE.last, CameraSupport.intParam("99999", 768, CameraSupport.MAX_SIZE_RANGE))
        assertEquals(CameraSupport.QUALITY_RANGE.first, CameraSupport.intParam("-3", 85, CameraSupport.QUALITY_RANGE))
    }

    @Test
    fun `source kinds are recognized`() {
        assertEquals(CameraSupport.SourceKind.CONTENT, CameraSupport.sourceKind("content://media/external/images/1"))
        assertEquals(CameraSupport.SourceKind.FILE_URI, CameraSupport.sourceKind("file:///sdcard/a.jpg"))
        assertEquals(CameraSupport.SourceKind.REMOTE, CameraSupport.sourceKind("https://x/y.png"))
        assertEquals(CameraSupport.SourceKind.PATH, CameraSupport.sourceKind("/sdcard/a.jpg"))
        assertEquals(CameraSupport.SourceKind.UNKNOWN, CameraSupport.sourceKind("a.jpg"))
    }

    @Test
    fun `config clamps size and quality`() {
        assertEquals(CameraConfig(768, 85), CameraConfig.from(emptyMap()))
        assertEquals(CameraConfig(1024, 60), CameraConfig.from(mapOf("maxSize" to "1024", "quality" to "60")))
        assertEquals(
            CameraConfig(CameraSupport.MAX_SIZE_RANGE.last, CameraSupport.QUALITY_RANGE.first),
            CameraConfig.from(mapOf("maxSize" to "999999", "quality" to "1")),
        )
    }
}
