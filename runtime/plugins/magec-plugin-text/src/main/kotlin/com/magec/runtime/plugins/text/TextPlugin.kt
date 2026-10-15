package com.magec.runtime.plugins.text

import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen

/**
 * Factory plugin: pure string transformations.
 *
 * The App Inventor `text` block set (split/join/replace/trim/case/contains)
 * reduced to primitives that compose through `call` chains: every action
 * returns `{value}` and, when useful, a typed companion. Result values feed
 * the next call's params via `${result.value}` (already supported by codegen),
 * so no extra templating is needed for concatenation.
 *
 * ```yaml
 * plugins:
 *   - {id: text, version: "1.0.0"}
 * screens:
 *   Musica:
 *     events:
 *       - plugin: http
 *         event: tick
 *         onEvent:
 *           - type: call
 *             plugin: text
 *             action: after
 *             params: {text: "${event.url}", delimiter: "v="}
 *             onSuccess:
 *               - {type: set, field: videoId, value: "${result.value}"}
 * ```
 *
 * Actions (all return `{value}`):
 * - `trim`, `upper`, `lower`                     → `{text}`
 * - `after`, `before`, `afterLast`, `beforeLast` → `{text, delimiter}`
 * - `replace`, `replaceRegex`                    → `{text, search|pattern, replacement}`
 * - `substring`                                  → `{text, start, end?}`
 * - `length`                                     → `{text}` (value is Int)
 * - `contains`, `startsWith`, `endsWith`, `matches` → `{text, search|prefix|suffix|pattern}` (value is Boolean)
 * - `isBlank`                                    → `{text}` (value is Boolean)
 * - `orDefault`                                  → `{text, fallback}`
 * - `urlEncode`, `urlDecode`                     → `{text}`
 * - `extract`                                    → `{text, pattern, group?}`
 *
 * No config, no screens. Invalid parameters return `ActionResult.Error` with
 * a readable message; never a silent wrong answer.
 */
class TextPlugin : MagecPlugin {
    override val id = "text"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null

    override fun configure(config: Map<String, String>) {
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        register(registry, "trim") { p -> value(TextOps.trim(p.text())) }
        register(registry, "upper") { p -> value(TextOps.upper(p.text())) }
        register(registry, "lower") { p -> value(TextOps.lower(p.text())) }

        register(registry, "after") { p -> value(TextOps.after(p.text(), p.required("delimiter"))) }
        register(registry, "before") { p -> value(TextOps.before(p.text(), p.required("delimiter"))) }
        register(registry, "afterLast") { p -> value(TextOps.afterLast(p.text(), p.required("delimiter"))) }
        register(registry, "beforeLast") { p -> value(TextOps.beforeLast(p.text(), p.required("delimiter"))) }

        register(registry, "replace") { p ->
            value(TextOps.replace(p.text(), p.required("search"), p.optional("replacement")))
        }
        register(registry, "replaceRegex") { p ->
            value(TextOps.replaceRegex(p.text(), p.required("pattern"), p.optional("replacement")))
        }
        register(registry, "substring") { p ->
            value(TextOps.substring(p.text(), p.intParam("start", required = true)!!, p.intParam("end")))
        }
        register(registry, "length") { p -> value(TextOps.length(p.text())) }

        register(registry, "contains") { p -> value(TextOps.contains(p.text(), p.required("search"))) }
        register(registry, "startsWith") { p -> value(TextOps.startsWith(p.text(), p.required("prefix"))) }
        register(registry, "endsWith") { p -> value(TextOps.endsWith(p.text(), p.required("suffix"))) }
        register(registry, "matches") { p -> value(TextOps.matches(p.text(), p.required("pattern"))) }
        register(registry, "isBlank") { p -> value(TextOps.isBlank(p.text())) }

        register(registry, "orDefault") { p ->
            value(TextOps.orDefault(p.text(), p.required("fallback")))
        }
        register(registry, "urlEncode") { p -> value(TextOps.urlEncode(p.text())) }
        register(registry, "urlDecode") { p -> value(TextOps.urlDecode(p.text())) }
        register(registry, "extract") { p ->
            value(TextOps.extract(p.text(), p.required("pattern"), p.intParam("group")))
        }
    }

    override fun screens(): List<PluginScreen> = emptyList()

    override fun config(): PluginConfig? = config

    // ── Registro con errores legibles ──────────────────────────────────────

    private fun register(
        registry: PluginRegistry,
        action: String,
        op: (Params) -> Any?,
    ) {
        registry.registerAction("text.$action") { input ->
            val params = Params(input.params)
            try {
                ActionResult.Success(mapOf("value" to op(params)))
            } catch (e: IllegalArgumentException) {
                ActionResult.Error("text.$action: ${e.message}")
            }
        }
    }

    private fun value(v: String): Any? = v
    private fun value(v: Int): Any? = v
    private fun value(v: Boolean): Any? = v

    /** Acceso tipado a los params con errores legibles. */
    private class Params(private val raw: Map<String, Any?>) {
        fun optional(key: String): String = raw[key]?.toString() ?: ""

        fun required(key: String): String =
            optional(key).ifEmpty {
                throw IllegalArgumentException("missing '$key' parameter")
            }

        /** `text` defaults to the empty string (useful for optional inputs). */
        fun text(): String = optional("text")

        fun intParam(key: String, required: Boolean = false): Int? {
            val value = optional(key)
            if (value.isEmpty()) {
                if (required) throw IllegalArgumentException("missing '$key' parameter")
                return null
            }
            return value.toIntOrNull()
                ?: throw IllegalArgumentException("'$key' must be an integer, got '$value'")
        }
    }
}