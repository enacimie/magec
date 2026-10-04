package com.magec.runtime.miniapp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Modelo de pantalla de mini-app (subconjunto runtime del DSL).
 *
 * Este modelo es lo que un archivo `screens/<id>.yaml` describe. Se
 * mantiene deliberadamente pequeño: solo lo que el intérprete puede
 * renderizar hoy; campos desconocidos se ignoran (los paquetes viejos
 * conviven con versiones nuevas del runtime).
 */
@Serializable
data class MiniAppScreen(
    val type: MiniAppScreenType,
    val entity: String? = null,
    val label: String? = null,
    val sort: String? = null,
    val search: List<String> = emptyList(),
    val items: MiniAppItems? = null,
    val fields: List<String> = emptyList(),
    /** Wizard steps: ordered step title -> field names. */
    val steps: Map<String, List<String>> = emptyMap(),
    val layout: MiniAppFormLayout = MiniAppFormLayout.VERTICAL,
    val title: String? = null,
    val message: String? = null,
)

@Serializable
enum class MiniAppScreenType {
    @SerialName("list") LIST,
    @SerialName("detail") DETAIL,
    @SerialName("form") FORM,
    @SerialName("wizard") WIZARD,
    @SerialName("dashboard") DASHBOARD,
    @SerialName("settings") SETTINGS,
    @SerialName("web") WEB,
}

@Serializable
enum class MiniAppFormLayout {
    @SerialName("vertical") VERTICAL,
    @SerialName("horizontal") HORIZONTAL,
    @SerialName("grid") GRID,
}

@Serializable
data class MiniAppItems(
    val title: String,
    val subtitle: String? = null,
    val trailing: String? = null,
    val image: String? = null,
)
