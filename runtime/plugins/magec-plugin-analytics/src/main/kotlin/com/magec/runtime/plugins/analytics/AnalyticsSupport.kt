package com.magec.runtime.plugins.analytics

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Event recorded in the local store. */
@Serializable
data class AnalyticsEvent(
    val at: Long,
    val name: String,
    /** "event" o "screen". */
    val kind: String = "event",
    val label: String = "",
)

/** Resumen real calculado sobre los eventos guardados. */
data class AnalyticsSummary(
    val total: Int,
    val byName: List<Pair<String, Int>>,
    val recent: List<AnalyticsEvent>,
)

/** Codec of the local store (JSON in SharedPreferences). */
object AnalyticsCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(events: List<AnalyticsEvent>): String = json.encodeToString(events)

    fun decode(raw: String?): List<AnalyticsEvent> =
        if (raw.isNullOrBlank()) emptyList() else json.decodeFromString(raw)
}

/** Store aggregation and limits. Pure (JVM-testable). */
object AnalyticsSupport {

    /** Local store cap: the most recent events are kept. */
    const val MAX_EVENTS = 500

    fun append(events: List<AnalyticsEvent>, event: AnalyticsEvent): List<AnalyticsEvent> =
        (events + event).takeLast(MAX_EVENTS)

    fun summarize(events: List<AnalyticsEvent>, top: Int = 5, recent: Int = 5): AnalyticsSummary {
        val byName = events.groupingBy { it.name }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(top)
            .map { it.key to it.value }
        return AnalyticsSummary(
            total = events.size,
            byName = byName,
            recent = events.takeLast(recent).reversed(),
        )
    }

    /** "12 s ago", "5 min ago", "3 h ago", "2 days ago". */
    fun formatAge(at: Long, now: Long): String {
        val delta = (now - at).coerceAtLeast(0)
        return when {
            delta < 60_000 -> "hace ${delta / 1000} s"
            delta < 3_600_000 -> "hace ${delta / 60_000} min"
            delta < 48 * 3_600_000 -> "hace ${delta / 3_600_000} h"
            else -> "hace ${delta / (24 * 3_600_000)} días"
        }
    }
}
