package com.magec.runtime.plugins.sensors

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
 * Plugin de fábrica: sensores del dispositivo.
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: sensors
 *     version: "1.0.0"
 *     config:
 *       rate: "game"      # ui | normal | game | fastest
 *       smoothing: "5"    # ventana de media móvil (1-50)
 * ```
 *
 * Acciones:
 * - `sensors.start` → `{running, warnings[]}`
 * - `sensors.stop` → `{running: false}`
 * - `sensors.read` → lecturas actuales (accelerometerX…, azimuth…, light, steps)
 *
 * Pantalla: `type: plugin`, `plugin: sensors`, `screen: live`.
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
        sensorConfig = SensorConfig.from(rate = config["rate"], smoothing = config["smoothing"])
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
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
