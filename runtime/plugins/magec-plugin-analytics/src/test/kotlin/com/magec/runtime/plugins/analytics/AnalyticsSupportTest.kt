package com.magec.runtime.plugins.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AnalyticsSupportTest {

    private fun event(name: String, at: Long = 0L, kind: String = "event") =
        AnalyticsEvent(at = at, name = name, kind = kind)

    @Test
    fun `append keeps the newest events under the cap`() {
        var events = emptyList<AnalyticsEvent>()
        repeat(AnalyticsSupport.MAX_EVENTS + 10) { index ->
            events = AnalyticsSupport.append(events, event("e$index", at = index.toLong()))
        }
        assertEquals(AnalyticsSupport.MAX_EVENTS, events.size)
        assertEquals("e${AnalyticsSupport.MAX_EVENTS + 9}", events.last().name)
        assertEquals("e10", events.first().name, "the oldest 10 must be dropped")
    }

    @Test
    fun `summary counts, orders and takes the most recent`() {
        val events = listOf(
            event("open", at = 1),
            event("open", at = 2),
            event("share", at = 3),
            event("open", at = 4),
            event("close", at = 5),
        )
        val summary = AnalyticsSupport.summarize(events, top = 2, recent = 2)
        assertEquals(5, summary.total)
        // Empates (share=1, close=1) se ordenan por nombre; top=2 corta ahí.
        assertEquals(listOf("open" to 3, "close" to 1), summary.byName)
        assertEquals(listOf("close", "open"), summary.recent.map { it.name })
    }

    @Test
    fun `ties are ordered by name for stable dashboards`() {
        val events = listOf(event("zeta"), event("alpha"), event("zeta"), event("alpha"))
        val summary = AnalyticsSupport.summarize(events)
        assertEquals(listOf("alpha" to 2, "zeta" to 2), summary.byName)
    }

    @Test
    fun `age formatting uses human units`() {
        val now = 1_000_000_000L
        assertEquals("hace 12 s", AnalyticsSupport.formatAge(now - 12_000, now))
        assertEquals("hace 5 min", AnalyticsSupport.formatAge(now - 5 * 60_000, now))
        assertEquals("hace 3 h", AnalyticsSupport.formatAge(now - 3 * 3_600_000, now))
        assertEquals("hace 2 días", AnalyticsSupport.formatAge(now - 2 * 24 * 3_600_000, now))
        assertEquals("hace 0 s", AnalyticsSupport.formatAge(now + 5_000, now), "future timestamps clamp")
    }

    @Test
    fun `codec round-trips and tolerates blanks`() {
        val events = listOf(event("a", at = 1), event("b", at = 2, kind = "screen"))
        assertEquals(events, AnalyticsCodec.decode(AnalyticsCodec.encode(events)))
        assertEquals(emptyList<AnalyticsEvent>(), AnalyticsCodec.decode(null))
        assertEquals(emptyList<AnalyticsEvent>(), AnalyticsCodec.decode(" "))
    }

    @Test
    fun `unknown json fields do not break stored data`() {
        val raw = """[{"at":1,"name":"a","kind":"event","label":"","extra":"x"}]"""
        assertEquals(1, AnalyticsCodec.decode(raw).size)
    }
}
