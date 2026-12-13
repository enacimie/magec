package com.magec.runtime.plugins.keyvalue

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
 * Factory plugin: persistent key-value store (TinyDB style).
 *
 * Configuration in app.yaml:
 * ```yaml
 * plugins:
 *   - id: keyvalue
 *     version: "1.0.0"
 *     config:
 *       namespace: "puntal"
 * ```
 *
 * Acciones: `keyvalue.get`, `keyvalue.set`, `keyvalue.remove`, `keyvalue.clearAll`.
 */
class KeyValuePlugin : MagecPlugin {
    override val id = "keyvalue"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var namespace: String = "default"
    private var config: PluginConfig? = null

    /**
     * The store is created lazily on first use (app startup),
     * when Koin's Context is already available; `configure` has already run
     * applied at that moment (the codegen emits it before registration).
     */
    private val store: KeyValueStore by lazy {
        val context = KoinJavaComponent.getKoin().get<Context>()
        KeyValueStore(
            SharedPreferencesKeyValueBackend(context, storeName = "magec_keyvalue_$namespace"),
        )
    }

    override fun configure(config: Map<String, String>) {
        namespace = config["namespace"]?.takeIf { it.isNotBlank() } ?: "default"
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        registry.registerAction("keyvalue.get") { input ->
            val key = input.params["key"] as? String
            if (key.isNullOrBlank()) {
                ActionResult.Error("keyvalue.get requires a 'key' parameter")
            } else {
                val value = store.get(key)
                ActionResult.Success(
                    mapOf(
                        "key" to key,
                        "found" to (value != null),
                        "value" to (value ?: ""),
                    )
                )
            }
        }

        registry.registerAction("keyvalue.set") { input ->
            val key = input.params["key"] as? String
            val value = input.params["value"]?.toString()
            if (key.isNullOrBlank() || value == null) {
                ActionResult.Error("keyvalue.set requires 'key' and 'value' parameters")
            } else {
                store.set(key, value)
                ActionResult.Success(mapOf("key" to key, "value" to value))
            }
        }

        registry.registerAction("keyvalue.remove") { input ->
            val key = input.params["key"] as? String
            if (key.isNullOrBlank()) {
                ActionResult.Error("keyvalue.remove requires a 'key' parameter")
            } else {
                ActionResult.Success(mapOf("key" to key, "removed" to store.remove(key)))
            }
        }

        registry.registerAction("keyvalue.clearAll") {
            store.clearAll()
            ActionResult.Success(mapOf("cleared" to true))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "keyvalue/store",
            label = "Almacén",
        ) { navController: NavController -> KeyValueStoreScreen(navController, store) },
    )

    override fun config(): PluginConfig? = config
}
