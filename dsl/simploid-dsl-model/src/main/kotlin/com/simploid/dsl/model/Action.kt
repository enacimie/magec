package com.simploid.dsl.model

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
    val worker: String? = null,
    val constraints: String? = null,
    val message: String? = null,
    val title: String? = null,
    val permission: String? = null,
    val onSuccess: List<Action>? = null,
    val onError: List<Action>? = null,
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
    @SerialName("logout") LOGOUT,
    @SerialName("startWorker") START_WORKER,
    @SerialName("submitForm") SUBMIT_FORM,
    @SerialName("refresh") REFRESH,
    @SerialName("showSnackbar") SHOW_SNACKBAR,
    @SerialName("showDialog") SHOW_DIALOG,
    @SerialName("requestPermission") REQUEST_PERMISSION,
}
