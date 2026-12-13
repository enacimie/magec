package com.magec.runtime.miniapp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Mini-app screen model (runtime subset of the DSL).
 *
 * This model is what a `screens/<id>.yaml` file describes. It uses **the
 * same vocabulary as app.yaml** (actions, type: plugin, params...) so that
 * anyone who can write an app can write a mini-app. Unknown fields
 * are ignored (old packages coexist with new runtime versions).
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
     * Form/detail fields, in order. Each entry is a field name of
     * field (`- title`) or an embedded component (F4):
     * `- component: {plugin: palette, component: swatches, props: {...}}`.
     */
    val fields: List<MiniAppField> = emptyList(),
    /** Wizard steps: ordered step title -> field names. */
    val steps: Map<String, List<String>> = emptyMap(),
    val layout: MiniAppFormLayout = MiniAppFormLayout.VERTICAL,
    val title: String? = null,
    val message: String? = null,
    /** Buttons of the screen (detail/form/wizard/list). */
    val actions: List<MiniAppAction> = emptyList(),
    /** Subscriptions to host events (detail/form/wizard). */
    val events: List<MiniAppEvent> = emptyList(),
    /** `type: plugin`: id of the host plugin. */
    val plugin: String? = null,
    /** `type: plugin`: id of the plugin screen (`chat`, `draw`, `live`...). */
    val screen: String? = null,
    /** `type: plugin`: screen params (supported by `composableWithParams`). */
    val params: Map<String, String> = emptyMap(),
    /** `type: web`: URL a cargar. */
    val url: String? = null,
    /** List screen: detail screen a row navigates to. */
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

/** Button/action of a mini-app screen. */
@Serializable
data class MiniAppAction(
    val type: MiniAppActionType,
    val label: String? = null,
    /** `navigate`: route (`"form"` relative to the mini-app, or full). */
    val route: String? = null,
    /** `showSnackbar`: text. */
    val message: String? = null,
    /** `showDialog`/`showChoose`: optional title. */
    val title: String? = null,
    /** `showChoose`: exactly two option labels (first = `then`, second = `else`). */
    val options: List<String> = emptyList(),
    /** `showChoose`: whether tapping outside / Back dismisses without choosing. */
    val cancelable: Boolean? = null,
    /** `call`: host plugin. */
    val plugin: String? = null,
    /** `call`: plugin action. */
    val action: String? = null,
    /** `call`: params (literal, `=campo` or chained `${result.clave}`). */
    val params: Map<String, String> = emptyMap(),
    /** `set`: field to write. */
    val field: String? = null,
    /** `set`/`share`: value (accepts `=campo` and `${result.clave}`). */
    val value: String? = null,
    /** `openUrl`: URL. */
    val url: String? = null,
    /** `requestPermission`: permission (short name or literal manifest). */
    val permission: String? = null,
    /** Prior confirmation to the user (dialog text). */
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
    /** Real system dialog (`permission` + granted/denied branches). */
    @SerialName("requestPermission") REQUEST_PERMISSION,
    /** Conditional: `left`/`op`/`right` + `then`/`else` branches. */
    @SerialName("if") IF,
}

/** Subscription to a host event (same vocabulary as app.yaml). */
@Serializable
data class MiniAppEvent(
    val plugin: String? = null,
    val event: String? = null,
    /** Minimum interval between runs in ms (0 = every event). */
    val throttleMs: String? = null,
    val onEvent: List<MiniAppAction> = emptyList(),
)
