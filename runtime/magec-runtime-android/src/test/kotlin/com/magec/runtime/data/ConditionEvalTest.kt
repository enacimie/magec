package com.magec.runtime.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConditionEvalTest {

    @Test
    fun `numeric comparison when both sides are numbers`() {
        assertTrue(ConditionEval.compare("10", "gt", 5))
        assertTrue(ConditionEval.compare(3.5, "gt", "3"))
        assertFalse(ConditionEval.compare("10", "lt", "9"))
        assertTrue(ConditionEval.compare("5", "gte", "5"))
        assertTrue(ConditionEval.compare("5", "lte", "5"))
    }

    @Test
    fun `string comparison when not numeric`() {
        assertTrue(ConditionEval.compare("b", "gt", "a"))
        assertTrue(ConditionEval.compare("a", "lt", "b"))
        assertEquals(true, ConditionEval.compare("hola", "eq", "hola"))
        assertEquals(true, ConditionEval.compare("hola", "neq", "adios"))
    }

    @Test
    fun `text operators`() {
        assertTrue(ConditionEval.compare("canción.mp3", "endsWith", ".mp3"))
        assertTrue(ConditionEval.compare("https://x", "startsWith", "https://"))
        assertTrue(ConditionEval.compare("abc123", "matches", "\\d+"))
        assertTrue(ConditionEval.compare("hello", "contains", "ell"))
    }

    @Test
    fun `blank and null operators`() {
        assertTrue(ConditionEval.compare("   ", "isBlank", null))
        assertFalse(ConditionEval.compare("x", "isBlank", null))
        assertTrue(ConditionEval.compare("x", "isNotEmpty", null))
        assertTrue(ConditionEval.compare(null, "isNull", null))
        assertTrue(ConditionEval.compare("x", "isNotNull", null))
    }

    @Test
    fun `unknown operator fails loudly`() {
        val error = runCatching { ConditionEval.compare("a", "bogus", "b") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `dataOrNull unwraps only Success`() {
        assertEquals("x", AsyncValue.Success("x").dataOrNull())
        assertNull(AsyncValue.Loading.dataOrNull())
        assertNull(AsyncValue.Empty.dataOrNull())
        assertNull(AsyncValue.Error(RuntimeException("boom")).dataOrNull())
    }
}