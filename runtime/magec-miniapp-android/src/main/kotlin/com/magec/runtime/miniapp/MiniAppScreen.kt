package com.magec.runtime.miniapp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Modelo de pantalla de mini-app (subconjunto runtime del DSL).
 *
 * Este modelo es lo que un archivo `screens/<id>.yaml` describe. Usa **el
 * mismo vocabulario que app.yaml** (actions, type: plugin, params…) para que
 * quien sabe escribir una app sepa escribir una mini-app. Campos desconocidos
 * se ignoran (los paquetes viejos conviven con versiones nuevas del runtime).
 */
@Serializable
data class MiniAppScreen(
    val type: MiniAppScreenType,
    val entity: String? = null,
    val label: String? = null,
    val sort: String? = null,
    val search: List<String> = emptyList(),
    val items: MiniAppItems? = null,
    /**
     * Campos del formulario/detalle, en orden. Cada entrada es un nombre de
     * campo (`- title`) o un componente embebido (F4):
     * `- component: {plugin: palette, component: swatches, props: {...}}`.
     */
    val fields: List<MiniAppField> = emptyList(),
    /** Wizard steps: ordered step title -> field names. */
    val steps: Map<String, List<String>> = emptyMap(),
    val layout: MiniAppFormLayout = MiniAppFormLayout.VERTICAL,
    val title: String? = null,
    val message: String? = null,
    /** Botones de la pantalla (detail/form/wizard/list). */
    val actions: List<MiniAppAction> = emptyList(),
    /** Suscripciones a eventos del anfitrión (detail/form/wizard). */
    val events: List<MiniAppEvent> = emptyList(),
    /** `type: plugin`: id del plugin del anfitrión. */
    val plugin: String? = null,
    /** `type: plugin`: id de la pantalla del plugin (`chat`, `draw`, `live`…). */
    val screen: String? = null,
    /** `type: plugin`: params de la pantalla (los soporta `composableWithParams`). */
    val params: Map<String, String> = emptyMap(),
    /** `type: web`: URL a cargar. */
    val url: String? = null,
    /** Pantalla de lista: pantalla de detalle a la que navega una fila. */
    val detail: String? = null,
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
    @SerialName("plugin") PLUGIN,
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

/** Botón/acción de una pantalla de mini-app. */
@Serializable
data class MiniAppAction(
    val type: MiniAppActionType,
    val label: String? = null,
    /** `navigate`: ruta (`"form"` relativa a la mini-app o completa). */
    val route: String? = null,
    /** `showSnackbar`: texto. */
    val message: String? = null,
    /** `showDialog`/`showChoose`: optional title. */
    val title: String? = null,
    /** `showChoose`: exactly two option labels (first = `then`, second = `else`). */
    val options: List<String> = emptyList(),
    /** `showChoose`: whether tapping outside / Back dismisses without choosing. */
    val cancelable: Boolean? = null,
    /** `call`: plugin del anfitrión. */
    val plugin: String? = null,
    /** `call`: acción del plugin. */
    val action: String? = null,
    /** `call`: params (literal, `=campo` o `${result.clave}` encadenado). */
    val params: Map<String, String> = emptyMap(),
    /** `set`: campo a escribir. */
    val field: String? = null,
    /** `set`/`share`: valor (acepta `=campo` y `${result.clave}`). */
    val value: String? = null,
    /** `openUrl`: URL. */
    val url: String? = null,
    /** `requestPermission`: permiso (nombre corto o manifiesto literal). */
    val permission: String? = null,
    /** Confirmación previa al usuario (texto del diálogo). */
    val confirm: String? = null,
    /** Éxito de `call` / concedido de `requestPermission`. */
    val onSuccess: List<MiniAppAction> = emptyList(),
    /**
     * Failure of `call` / denial of `requestPermission`.
     * Absent (`null`): default snackbar. Empty list: deliberate silence.
     */
    val onError: List<MiniAppAction>? = null,
    /** `if`: left operand (literal, `=field`, `${result.x}`, `${event.x}`). */
    val left: String? = null,
    /** `if`: operator (same set as `ConditionEval`). */
    val op: String? = null,
    /** `if`: right operand (optional for `isBlank`/`isNull`/…). */
    val right: String? = null,
    /** `if`: branch when the condition holds. */
    @SerialName("then") val thenActions: List<MiniAppAction>? = null,
    /** `if`: branch when it does not hold. */
    @SerialName("else") val elseActions: List<MiniAppAction>? = null,
)

@Serializable
enum class MiniAppActionType {
    @SerialName("call") CALL,
    @SerialName("set") SET,
    @SerialName("navigate") NAVIGATE,
    @SerialName("back") BACK,
    @SerialName("openUrl") OPEN_URL,
    @SerialName("share") SHARE,
    @SerialName("showSnackbar") SNACKBAR,
    /** Modal alert dialog (`title` optional + `message`). */
    @SerialName("showDialog") SHOW_DIALOG,
    /** Two-button choose dialog (`message` + exactly two `options` + `then`/`else`). */
    @SerialName("showChoose") SHOW_CHOOSE,
    /** Diálogo real del sistema (`permission` + ramas granted/denied). */
    @SerialName("requestPermission") REQUEST_PERMISSION,
    /** Conditional: `left`/`op`/`right` + `then`/`else` branches. */
    @SerialName("if") IF,
}

/** Suscripción a un evento del anfitrión (mismo vocabulario que app.yaml). */
@Serializable
data class MiniAppEvent(
    val plugin: String? = null,
    val event: String? = null,
    /** Intervalo mínimo entre ejecuciones en ms (0 = cada evento). */
    val throttleMs: String? = null,
    val onEvent: List<MiniAppAction> = emptyList(),
)
