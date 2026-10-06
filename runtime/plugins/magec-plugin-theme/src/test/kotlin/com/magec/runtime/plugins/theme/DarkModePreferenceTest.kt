package com.magec.runtime.plugins.theme

import com.magec.runtime.theme.DarkModePreference
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DarkModePreferenceTest {

    @Test
    fun `ids round-trip between app yaml and runtime`() {
        assertEquals("light", DarkModePreference.NEVER.id)
        assertEquals("dark", DarkModePreference.ALWAYS.id)
        assertEquals("system", DarkModePreference.SYSTEM.id)
        DarkModePreference.entries.forEach { preference ->
            assertEquals(preference, DarkModePreference.fromId(preference.id))
        }
    }

    @Test
    fun `parse accepts ids and spanish aliases case-insensitively`() {
        assertEquals(DarkModePreference.NEVER, DarkModePreference.parse("light"))
        assertEquals(DarkModePreference.NEVER, DarkModePreference.parse(" Claro "))
        assertEquals(DarkModePreference.ALWAYS, DarkModePreference.parse("dark"))
        assertEquals(DarkModePreference.ALWAYS, DarkModePreference.parse("OSCURO"))
        assertEquals(DarkModePreference.SYSTEM, DarkModePreference.parse("system"))
        assertEquals(DarkModePreference.SYSTEM, DarkModePreference.parse("auto"))
        assertEquals(DarkModePreference.SYSTEM, DarkModePreference.parse("sistema"))
    }

    @Test
    fun `unknown values are rejected instead of silently defaulting`() {
        assertNull(DarkModePreference.parse("arcoiris"))
        assertNull(DarkModePreference.parse(""))
        assertNull(DarkModePreference.parse(null))
        assertNull(DarkModePreference.fromId("rainbow"))
    }
}
