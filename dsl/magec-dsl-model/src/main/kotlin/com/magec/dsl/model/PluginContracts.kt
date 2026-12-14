package com.magec.dsl.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * What each plugin action actually reads and produces, derived from the runtime
 * sources (tools/derive-plugin-contracts.py) and shipped as a resource.
 *
 * Why it exists: a `type: call` whose parameter name no implementation reads was
 * accepted silently, and `${result.key}` for a key the action never returns resolved
 * to an empty string. Both were observed in the autonomous-authoring trials (an
 * `alarms.schedule` call invented a parameter and the reminder silently lacked it).
 * Blocking with the real vocabulary turns that into a build error with the answer.
 *
 * The table is not hand-maintained: `--check` in the generator fails when the runtime
 * and the committed file disagree, and [covers] keeps the catalog and the table in step.
 */
object PluginContracts {

    /** params and results known for one `plugin.action`. */
    data class Contract(val params: Set<String>, val results: Set<String>)

    private val table: Map<String, Map<String, Contract>> by lazy { load() }

    private fun load(): Map<String, Map<String, Contract>> {
        val stream = PluginContracts::class.java.classLoader.getResourceAsStream("plugin-contracts.json")
            ?: return emptyMap()
        val root = Json.parseToJsonElement(stream.bufferedReader().readText()).jsonObject
        return root.mapValues { (_, plugins) ->
            plugins.jsonObject.mapValues { (action, body) ->
                val obj = body.jsonObject
                Contract(
                    params = obj["params"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet(),
                    results = obj["results"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet(),
                )
            }
        }
    }

    /** Null when the action has no derived contract (never blocks on absence). */
    fun of(pluginId: String, actionId: String): Contract? = table[pluginId]?.get(actionId)

    fun params(pluginId: String, actionId: String): Set<String>? = of(pluginId, actionId)?.params

    fun results(pluginId: String, actionId: String): Set<String>? = of(pluginId, actionId)?.results

    /** Every catalog action of a CODE_PLUGIN must appear in the table. */
    fun covers(entries: List<PluginCatalog.Entry>): List<String> =
        entries.filter { it.kind == PluginCatalog.Kind.CODE_PLUGIN }
            .flatMap { e -> e.actions.mapNotNull { a -> if (of(e.id, a) == null) "${e.id}.$a" else null } }

    /** Plugins present in the table but absent from the catalog (stale entries). */
    fun orphans(entries: List<PluginCatalog.Entry>): List<String> {
        val known = entries.map { it.id }.toSet()
        return table.keys.filter { it !in known }.sorted()
    }
}
