package com.magec.runtime.plugins.arcade

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ArcadeImagesTest {

    @Test
    fun `sourceKind classifies without touching storage`() {
        assertEquals(ArcadeImages.SourceKind.REMOTE, ArcadeImages.sourceKind("https://example.com/a.png"))
        assertEquals(ArcadeImages.SourceKind.REMOTE, ArcadeImages.sourceKind("HTTP://example.com/a.png"))
        assertEquals(ArcadeImages.SourceKind.CONTENT, ArcadeImages.sourceKind("content://media/external/1"))
        assertEquals(ArcadeImages.SourceKind.FILE_URI, ArcadeImages.sourceKind("file:///sdcard/foto.jpg"))
        assertEquals(ArcadeImages.SourceKind.PATH, ArcadeImages.sourceKind("/sdcard/foto.jpg"))
        assertEquals(ArcadeImages.SourceKind.ASSET, ArcadeImages.sourceKind("assets/cartas/sol.png"))
        assertEquals(ArcadeImages.SourceKind.REMOTE, ArcadeImages.sourceKind("  https://example.com/a.png  "))
    }
}
