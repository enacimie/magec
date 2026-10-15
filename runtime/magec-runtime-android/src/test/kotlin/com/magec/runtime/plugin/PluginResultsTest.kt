package com.magec.runtime.plugin

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PluginResultsTest {

    @Test
    fun `put stores a value and clear consumes it`() {
        PluginResults.put("camera/capture", "content://photo/1")
        assertEquals("content://photo/1", PluginResults.value("camera/capture"))

        PluginResults.clear("camera/capture")
        assertNull(PluginResults.value("camera/capture"))
    }

    @Test
    fun `put replaces an existing value`() {
        PluginResults.put("camera/capture", "a")
        PluginResults.put("camera/capture", "b")
        assertEquals("b", PluginResults.value("camera/capture"))
        PluginResults.clear("camera/capture")
    }
}