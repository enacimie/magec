package com.magec.dsl.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class Screen(
    val type: ScreenType,
    val entity: String? = null,
    val label: String? = null,
    val sort: String? = null,
    val search: List<String> = emptyList(),
    val filter: List<FilterConfig> = emptyList(),
    val summary: Map<String, SummaryConfig> = emptyMap(),
    val items: ItemsConfig? = null,
    val empty: EmptyConfig? = null,
    /**
     * Form/detail fields, in render order. Each entry is
     * a field name (`- title`) or an embedded component (F4):
     * `- component: {plugin: palette, component: swatches, props: {...}}`.
     */
    val fields: List<FieldRef> = emptyList(),
    /** Wizard steps: ordered step title -> field names. Empty = plain form. */
    val steps: Map<String, List<String>> = emptyMap(),
    val layout: FormLayout = FormLayout.VERTICAL,
    val actions: List<Action> = emptyList(),
    val onSave: List<Action>? = null,
    val onDelete: List<Action>? = null,
    /** Suscripciones a eventos de plugins en streaming (F3). */
    val events: List<EventSubscription> = emptyList(),
    val sections: List<SettingsSection> = emptyList(),
    val widgets: List<Widget> = emptyList(),
    // ─── type: plugin (F7) ───────────────────────────────────────────────
    /** Id of the plugin providing the screen (e.g. "sensors"). */
    val plugin: String? = null,
    /** Screen id inside the plugin (e.g. "live"). */
    val screen: String? = null,
    /** Static parameters the plugin screen receives. */
    val params: Map<String, String> = emptyMap(),
)

/**
 * Subscription to a streaming plugin event (F3).
 *
 * ```yaml
 * events:
 *   - plugin: sensors
 *     event: motion
 *     throttleMs: "2000"   # minimum interval between runs (sampling)
 *     onEvent:
 *       - {type: set, field: lectura, value: "${event.accelerometerX}"}
 * ```
 *
 * `${event.<key>}` works like `${result.<key>}` but with the event's
 * data. Inside nested calls it stays available next to the
 * innermost `${result.x}`.
 */
@Serializable
data class EventSubscription(
    val plugin: String? = null,
    val event: String? = null,
    /** Minimum interval between runs in ms (0 = every event). */
    val throttleMs: String? = null,
    val onEvent: List<Action> = emptyList(),
)

@Serializable
enum class ScreenType {    @SerialName("list") LIST,
    @SerialName("detail") DETAIL,
    @SerialName("form") FORM,
    @SerialName("login") LOGIN,
    @SerialName("register") REGISTER,
    @SerialName("settings") SETTINGS,
    @SerialName("dashboard") DASHBOARD,
    @SerialName("web") WEB,
    @SerialName("wizard") WIZARD,
    /** Screen provided by a factory plugin (F7). */
    @SerialName("plugin") PLUGIN,
}

@Serializable
enum class FormLayout {
    @SerialName("vertical") VERTICAL,
    @SerialName("horizontal") HORIZONTAL,
    @SerialName("grid") GRID,
}

@Serializable
data class FilterConfig(
    val field: String,
    val type: FilterType,
)

@Serializable
enum class FilterType {
    @SerialName("chips") CHIPS,
    @SerialName("dateRange") DATE_RANGE,
    @SerialName("select") SELECT,
    @SerialName("toggle") TOGGLE,
}

@Serializable
data class SummaryConfig(
    val label: String? = null,
    val expression: String,
)

@Serializable
data class ItemsConfig(
    val title: String,
    val subtitle: String? = null,
    val trailing: String? = null,
    val image: String? = null,
)

@Serializable
data class EmptyConfig(
    val icon: String,
    val title: String,
    val message: String? = null,
)

@Serializable
data class SettingsSection(
    val title: String,
    val fields: List<String>,
)

@Serializable
data class Widget(
    val type: WidgetType,
    val kind: WidgetKind? = null,
    val entity: String? = null,
    val groupBy: String? = null,
    val value: String? = null,
    val label: String? = null,
    val expression: String? = null,
    val limit: Int? = null,
    val sort: String? = null,
)

@Serializable
enum class WidgetType {
    @SerialName("chart") CHART,
    @SerialName("stat") STAT,
    @SerialName("list") LIST,
}

@Serializable
enum class WidgetKind {
    @SerialName("pie") PIE,
    @SerialName("bar") BAR,
    @SerialName("line") LINE,
}