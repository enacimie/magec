package com.magec.runtime.plugins.sensors

import android.content.Context
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import org.koin.java.KoinJavaComponent

/**
 * Factory plugin: device sensors as inputs (games, immersive and
 * therapeutic apps).
 *
 * Configuration in app.yaml:
 * ```yaml
 * plugins:
 *   - id: sensors
 *     version: "1.0.0"
 *     config:
 *       rate: "game"      # ui | normal | game | fastest
 *       smoothing: "5"    # moving-average window (1-50)
 *       shakeThreshold: "12"   # m/s² above gravity (2-30)
 *       shakeDebounceMs: "800" # ms between shakes (200-5000)
 * ```
 *
 * Actions:
 * - `sensors.start` → `{running, warnings[]}`
 * - `sensors.stop` → `{running: false}`
 * - `sensors.read` → current readings (accelerometerX…, azimuth…,
 *   light, steps, proximity, pressure, humidity, temperature)
 *
 * Screen: `type: plugin`, `plugin: sensors`, `screen: live`.
 *
 * Events: `sensors.motion` → same keys as `sensors.read` (only while
 * running; requires a prior `sensors.start`; the initial empty value is
 * never emitted. Sampling (`throttleMs`) applies at subscription, not here.
 * - `sensors.shake` → `{strength}` on shake gestures (engine-debounced,
 *   no `throttleMs` needed).
 */
class SensorsPlugin : MagecPlugin {
    override val id = "sensors"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null
    private var sensorConfig: SensorConfig = SensorConfig.from(rate = null, smoothing = null)

    private val hub: SensorHub by lazy {
        val context = KoinJavaComponent.getKoin().get<Context>()
        SensorHub(context, sensorConfig)
    }

    override fun configure(config: Map<String, String>) {
        sensorConfig = SensorConfig.from(
            rate = config["rate"],
            smoothing = config["smoothing"],
            shakeThreshold = config["shakeThreshold"],
            shakeDebounceMs = config["shakeDebounceMs"],
        )
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        registry.registerEvent(
            "sensors.motion",
            hub.snapshot
                .filter { it != SensorSnapshot() }
                .map { SensorFormat.asActionMap(it) },
        )
        registry.registerEvent("sensors.shake", hub.shake)

        registry.registerAction("sensors.start") {
            val warnings = hub.start()
            ActionResult.Success(
                mapOf(
                    "running" to true,
                    "warnings" to warnings,
                )
            )
        }

        registry.registerAction("sensors.stop") {
            hub.stop()
            ActionResult.Success(mapOf("running" to false))
        }

        registry.registerAction("sensors.read") {
            ActionResult.Success(SensorFormat.asActionMap(hub.snapshot.value))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "sensors/live",
            label = "Sensores",
        ) { navController: NavController -> SensorsLiveScreen(navController, hub) },
    )

    override fun config(): PluginConfig? = config
}
