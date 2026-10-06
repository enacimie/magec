package com.magec.runtime.plugins.media

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MediaSupportTest {

    @Test
    fun `source kinds are recognized`() {
        assertEquals(MediaSupport.SourceKind.CONTENT, MediaSupport.sourceKind("content://media/audio/1"))
        // file:// es ruta local (setDataSource(String)), no content-URI.
        assertEquals(MediaSupport.SourceKind.LOCAL, MediaSupport.sourceKind("file:///sdcard/song.mp3"))
        assertEquals(MediaSupport.SourceKind.REMOTE, MediaSupport.sourceKind("https://x/v.mp4"))
        assertEquals(MediaSupport.SourceKind.REMOTE, MediaSupport.sourceKind("http://x/v.mp4"))
        assertEquals(MediaSupport.SourceKind.LOCAL, MediaSupport.sourceKind("/sdcard/song.mp3"))
        assertEquals(MediaSupport.SourceKind.UNKNOWN, MediaSupport.sourceKind("song.mp3"))
    }

    @Test
    fun `display name drops paths, queries and fragments`() {
        assertEquals("song.mp3", MediaSupport.displayName("/sdcard/Music/song.mp3"))
        assertEquals("video.mp4", MediaSupport.displayName("https://cdn.example.com/a/b/video.mp4?token=1#t=2"))
        assertEquals("live", MediaSupport.displayName("https://radio.example.com/live/"))
        assertEquals("sin-ruta", MediaSupport.displayName("sin-ruta"))
    }

    @Test
    fun `video detection uses the extension`() {
        assertTrue(MediaSupport.looksLikeVideo("https://x/clip.mp4"))
        assertTrue(MediaSupport.looksLikeVideo("/sdcard/VIDEO.MKV"))
        assertTrue(MediaSupport.looksLikeVideo("short.webm?x=1"))
        assertFalse(MediaSupport.looksLikeVideo("https://radio/live"))
        assertFalse(MediaSupport.looksLikeVideo("/sdcard/album.mp3"))
        assertFalse(MediaSupport.looksLikeVideo(""))
    }

    @Test
    fun `time formatting adapts to duration`() {
        assertEquals("—", MediaSupport.formatTime(-1))
        assertEquals("0:00", MediaSupport.formatTime(0))
        assertEquals("0:42", MediaSupport.formatTime(42_000))
        assertEquals("3:20", MediaSupport.formatTime(200_000))
        assertEquals("1:03:20", MediaSupport.formatTime(3_800_000))
        assertEquals("2:00:00", MediaSupport.formatTime(7_200_000))
    }

    @Test
    fun `config parses and clamps`() {
        assertEquals(MediaConfig(), MediaConfig.from(emptyMap()))
        assertEquals(
            MediaConfig(autoPlay = false, loop = true, volume = 0.4f),
            MediaConfig.from(mapOf("autoPlay" to "false", "loop" to "true", "volume" to "0.4")),
        )
        assertEquals(
            MediaConfig(autoPlay = true, loop = false, volume = 1f),
            MediaConfig.from(mapOf("autoPlay" to "quizá", "volume" to "9")),
        )
    }
}
