package com.magec.runtime.plugins.maps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import org.koin.java.KoinJavaComponent

/**
 * Plugin de fábrica: mapas por intents.
 *
 * No embebe un mapa (eso requeriría SDK de mapas con clave): abre la app de
 * mapas del dispositivo con los esquemas estándar y, si no hay ninguna,
 * cae al navegador con OpenStreetMap. El resultado dice qué se usó.
 *
 * Acciones:
 * - `maps.search` (`query`) → `{url, target}` — abre la búsqueda en mapas
 * - `maps.directions` (`destination`, `mode?`) → `{url, target}` — navegación
 * - `maps.open` (`coordinates` \"lat,lng\" o `latitude`+`longitude`, `label?`)
 *   → `{url, target}`
 *
 * Sin configuración ni pantallas.
 */
class MapsPlugin : MagecPlugin {
    override val id = "maps"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var pluginConfig: PluginConfig? = null

    override fun configure(config: Map<String, String>) {
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    override fun register(registry: PluginRegistry) {
        registry.registerAction("maps.search") { input ->
            val query = (input.params["query"] ?: input.params["q"])?.toString().orEmpty()
            MapsSupport.searchUrl(query).fold(
                onSuccess = { url -> open(url, MapsSupport.searchFallbackUrl(query)) },
                onFailure = { error -> ActionResult.Error(error.message ?: "Búsqueda no válida") },
            )
        }

        registry.registerAction("maps.directions") { input ->
            val destination = (input.params["destination"] ?: input.params["to"])?.toString().orEmpty()
            val mode = input.params["mode"]?.toString()
            MapsSupport.directionsUrl(destination, mode).fold(
                onSuccess = { url -> open(url, MapsSupport.directionsFallbackUrl(destination)) },
                onFailure = { error -> ActionResult.Error(error.message ?: "Destino no válido") },
            )
        }

        registry.registerAction("maps.open") { input ->
            val coordinates = MapsSupport.parseCoordinates(input.params["coordinates"]?.toString())
                ?: run {
                    val latitude = (input.params["latitude"] ?: input.params["lat"])?.toString()?.toDoubleOrNull()
                    val longitude = (input.params["longitude"] ?: input.params["lng"])?.toString()?.toDoubleOrNull()
                    if (latitude != null && longitude != null) latitude to longitude else null
                }
            if (coordinates == null) {
                ActionResult.Error(
                    "maps.open requires 'coordinates' (\"lat,lng\") o 'latitude'+'longitude'"
                )
            } else {
                val label = input.params["label"]?.toString()
                MapsSupport.coordinatesUrl(coordinates.first, coordinates.second, label).fold(
                    onSuccess = { url ->
                        open(url, MapsSupport.coordinatesFallbackUrl(coordinates.first, coordinates.second))
                    },
                    onFailure = { error -> ActionResult.Error(error.message ?: "Coordenadas no válidas") },
                )
            }
        }
    }

    override fun screens(): List<PluginScreen> = emptyList()

    /**
     * Lanza el intent nativo; si no hay app que lo atienda, abre el fallback
     * en el navegador; si tampoco, error honesto.
     */
    private fun open(nativeUrl: String, fallbackUrl: String): ActionResult {
        val context = context()
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(nativeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            ActionResult.Success(mapOf("url" to nativeUrl, "target" to "maps"))
        } catch (e: ActivityNotFoundException) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                ActionResult.Success(mapOf("url" to fallbackUrl, "target" to "browser"))
            } catch (second: ActivityNotFoundException) {
                ActionResult.Error(
                    "No hay ninguna app de mapas ni navegador instalado para abrir '$nativeUrl'"
                )
            }
        }
    }

    private fun context(): Context = KoinJavaComponent.getKoin().get<Context>()
}
