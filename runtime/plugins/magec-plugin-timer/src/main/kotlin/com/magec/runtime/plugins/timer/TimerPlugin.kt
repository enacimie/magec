package com.magec.runtime.plugins.timer

import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn

/**
 * Factory plugin: periodic tick source for polling and live displays
 * (the App Inventor `Clock.Timer` equivalent).
 *
 * ```yaml
 * plugins:
 *   - {id: timer, version: "1.0.0"}
 * screens:
 *   DibujoDetail:
 *     type: detail
 *     entity: Dibujo
 *     events:
 *       - plugin: timer
 *         event: tick
 *         throttleMs: "3000"   # the actual pace: poll every 3 s
 *         onEvent:
 *           - type: call
 *             plugin: http
 *             action: get
 *             params: {url: "https://example.com/status", jsonpath: "$.url"}
 * ```
 *
 * No actions, no screens: the event is the whole surface. The shared flow
 * runs only while subscribed (leaving every subscribed screen stops the
 * ticker within a second), so it never drains the battery.
 *
 * Events: `timer.tick` → `{t}` (epoch millis of the tick).
 */
class TimerPlugin : MagecPlugin {
    override val id = "timer"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null

    // Deliberately never cancelled: WhileSubscribed leaves no jobs behind
    // once subscriptions end, and cancelling here would break a late
    // resubscription in the same process. No native resources to release,
    // so onTeardown stays a no-op.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val shared = TimerTicks.flow().shareIn(
        scope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 1000L), replay = 0
    )

    override fun configure(config: Map<String, String>) {
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        registry.registerEvent("timer.tick", shared)
    }

    override fun screens(): List<PluginScreen> = emptyList()

    override fun config(): PluginConfig? = config
}
