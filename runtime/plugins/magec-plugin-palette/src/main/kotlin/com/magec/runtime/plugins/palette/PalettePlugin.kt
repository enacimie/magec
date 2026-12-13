package com.magec.runtime.plugins.palette

import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen

/**
 * Factory plugin: embeddable color picker (F4).
 *
 * It provides no actions nor screens: its value is the component
 * `palette/swatches`, which the generated screens render inside of
 * `fields:` and that writes the chosen color into the field given by the prop
 * `field`.
 *
 * ```yaml
 * plugins:
 *   - id: palette
 *     version: "1.0.0"
 * screens:
 *   NotaForm:
 *     type: form
 *     entity: Nota
 *     fields:
 *       - title
 *       - component: {plugin: palette, component: swatches, props: {field: color}}
 * ```
 */
class PalettePlugin : MagecPlugin {
    override val id = "palette"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null

    override fun configure(config: Map<String, String>) {
        this.config = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = config

    override fun register(registry: PluginRegistry) {
        registry.registerComponent("palette/swatches", PaletteSwatches())
    }

    override fun screens(): List<PluginScreen> = emptyList()
}
