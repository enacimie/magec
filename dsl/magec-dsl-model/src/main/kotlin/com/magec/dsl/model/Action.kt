package com.magec.dsl.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Action(
    val type: ActionType? = null,
    val label: String? = null,
    val icon: String? = null,
    val confirm: String? = null,
    val enabledIf: String? = null,
    val visibleIf: String? = null,
    val route: String? = null,
    val params: Map<String, String>? = null,
    val plugin: String? = null,
    val action: String? = null,
    val field: String? = null,
    val value: String? = null,
    val url: String? = null,
    val data: String? = null,
    val validate: Boolean? = null,
    val message: String? = null,
    val title: String? = null,
    val permission: String? = null,
    val onSuccess: List<Action>? = null,
    val onError: List<Action>? = null,
    // ── `type: if` (conditional inside chains) ───────────────────────────
    /** `if`: left operand (literal, `=SEL`, `${result.x}`, `${event.x}`). */
    val left: String? = null,
    /** `if`: operator (`eq`, `neq`, `gt`, `gte`, `lt`, `lte`, `contains`, …). */
    val op: String? = null,
    /** `if`: right operand (optional for `isBlank`/`isNull`/…). */
    val right: String? = null,
    /** `if`: actions when the condition holds. */
    @SerialName("then") val thenActions: List<Action>? = null,
    /** `if`: actions when the condition does not hold. */
    @SerialName("else") val elseActions: List<Action>? = null,
    /**
     * `navigate` to a plugin screen: field of the current entity that receives
     * the value the plugin screen returns (see `PluginResults`).
     */
    val resultField: String? = null,
    /**
     * `showChoose`: exactly two option labels. The first maps to `then` and the
     * second to `else`.
     */
    val options: List<String>? = null,
    /** `showChoose`: whether tapping outside / Back dismisses without choosing. */
    val cancelable: Boolean? = null,
)

@Serializable
enum class ActionType {
    @SerialName("navigate") NAVIGATE,
    @SerialName("back") BACK,
    @SerialName("save") SAVE,
    @SerialName("delete") DELETE,
    @SerialName("call") CALL,
    @SerialName("set") SET,
    @SerialName("openUrl") OPEN_URL,
    @SerialName("share") SHARE,
    @SerialName("showSnackbar") SHOW_SNACKBAR,
    @SerialName("showDialog") SHOW_DIALOG,
    @SerialName("showChoose") SHOW_CHOOSE,
    @SerialName("requestPermission") REQUEST_PERMISSION,
    @SerialName("if") IF,
}

/**
 * Canonical button text for this action: the author's label or, when absent,
 * a deterministic per-type fallback. It is THE shared source between the screen
 * codegen and the resource codegen: the button always references
 * `screen_<screen>_action_<snake(buttonLabel())>` and that key exists, so
 * no UI text is ever emitted as a literal (TMF invariant, static layer 3).
 */
fun Action.buttonLabel(): String = label?.takeIf { it.isNotBlank() }
    ?: when (type) {
        ActionType.NAVIGATE -> "Open"
        ActionType.SAVE -> "Save"
        ActionType.DELETE -> "Delete"
        ActionType.BACK -> "Back"
        ActionType.CALL -> (action ?: "action").replaceFirstChar { it.uppercase() }
        ActionType.REQUEST_PERMISSION -> "Allow ${(permission ?: "permission").substringAfterLast('.').lowercase()}"
        else -> "Action"
    }
