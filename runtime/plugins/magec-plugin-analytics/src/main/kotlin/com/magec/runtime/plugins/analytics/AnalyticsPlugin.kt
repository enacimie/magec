package com.magec.runtime.plugins.analytics

import android.content.Context
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import org.koin.java.KoinJavaComponent

/**
 * Plugin de fábrica: analítica local.
 *
 * Registra eventos y vistas de pantalla **en el dispositivo**
 * (SharedPreferences, hasta [AnalyticsSupport.MAX_EVENTS] eventos) y los
 * muestra en un dashboard real. No envía nada a ningún servidor: si quieres
 * analítica remota, exporta con las acciones o usa `http`/`openai`.
 *
 * Acciones:
 * - `analytics.track` (`name` o `event`, `label?`) → `{tracked: true, total}`
 * - `analytics.screenView` (`screen`) → `{tracked: true, total}`
 * - `analytics.clear` → `{cleared}` (cuántos se borraron)
 *
 * Pantalla: `type: plugin`, `plugin: analytics`, `screen: dashboard`.
 */
class AnalyticsPlugin : MagecPlugin {
    override val id = "analytics"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null

    override fun configure(config: Map<String, String>) {
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("analytics.track") { input ->
            val name = (input.params["name"] ?: input.params["event"])?.toString()?.trim()
            if (name.isNullOrEmpty()) {
                ActionResult.Error("analytics.track requires 'name'")
            } else {
                val label = input.params["label"]?.toString().orEmpty()
                val total = record(name, "event", label).size
                ActionResult.Success(mapOf("tracked" to true, "total" to total.toString()))
            }
        }

        registry.registerAction("analytics.screenView") { input ->
            val screen = input.params["screen"]?.toString()?.trim()
            if (screen.isNullOrEmpty()) {
                ActionResult.Error("analytics.screenView requires 'screen'")
            } else {
                val total = record(screen, "screen", "").size
                ActionResult.Success(mapOf("tracked" to true, "total" to total.toString()))
            }
        }

        registry.registerAction("analytics.clear") {
            val previous = events().size
            save(emptyList())
            ActionResult.Success(mapOf("cleared" to previous.toString()))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "analytics/dashboard",
            label = "Analítica",
        ) { navController: NavController -> AnalyticsDashboardScreen(navController, this) },
    )

    // ─── API usada también por la pantalla ───────────────────────────────

    fun events(): List<AnalyticsEvent> =
        runCatching { AnalyticsCodec.decode(preferences().getString(KEY_EVENTS, null)) }
            .getOrElse { emptyList() }

    fun summary(top: Int = 5, recent: Int = 5): AnalyticsSummary =
        AnalyticsSupport.summarize(events(), top, recent)

    fun clear() {
        save(emptyList())
    }

    private fun record(name: String, kind: String, label: String): List<AnalyticsEvent> {
        val updated = AnalyticsSupport.append(
            events(),
            AnalyticsEvent(at = System.currentTimeMillis(), name = name, kind = kind, label = label),
        )
        save(updated)
        return updated
    }

    private fun save(events: List<AnalyticsEvent>) {
        preferences().edit().putString(KEY_EVENTS, AnalyticsCodec.encode(events)).apply()
    }

    private fun preferences() =
        context().getSharedPreferences("magec_analytics", Context.MODE_PRIVATE)

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()

    private companion object {
        const val KEY_EVENTS = "events"
    }
}
