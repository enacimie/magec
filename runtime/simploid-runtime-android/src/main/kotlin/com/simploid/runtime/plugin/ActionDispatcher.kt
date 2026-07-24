package com.simploid.runtime.plugin

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

sealed class AppAction {
    data class Navigate(val route: String, val params: Map<String, String> = emptyMap()) : AppAction()
    object Back : AppAction()
    data class Save(val validate: Boolean = true) : AppAction()
    data class Delete(val confirm: String? = null) : AppAction()
    data class CallPlugin(val plugin: String, val action: String, val params: Map<String, Any?> = emptyMap()) : AppAction()
    data class SetField(val field: String, val value: Any?) : AppAction()
    data class OpenUrl(val url: String) : AppAction()
    data class Share(val data: String) : AppAction()
    data class Logout(val confirm: String? = null) : AppAction()
    data class ShowSnackbar(val message: String) : AppAction()
    data class ShowDialog(val title: String, val message: String) : AppAction()
    object Refresh : AppAction()
    object SubmitForm : AppAction()
}

data class ActionContext(
    val entityId: String? = null,
    val formValues: Map<String, Any?> = emptyMap(),
    val pluginResult: Map<String, Any?>? = null,
)

class ActionDispatcher(
    private val pluginRegistry: PluginRegistry,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main),
) {
    var onNavigate: ((String, Map<String, String>) -> Unit)? = null
    var onBack: (() -> Unit)? = null
    var onSave: ((Boolean) -> Unit)? = null
    var onDelete: ((String?) -> Unit)? = null
    var onSetField: ((String, Any?) -> Unit)? = null
    var onOpenUrl: ((String) -> Unit)? = null
    var onShare: ((String) -> Unit)? = null
    var onLogout: ((String?) -> Unit)? = null
    var onShowSnackbar: ((String) -> Unit)? = null
    var onShowDialog: ((String, String) -> Unit)? = null
    var onRefresh: (() -> Unit)? = null
    var onSubmitForm: (() -> Unit)? = null

    fun dispatch(action: AppAction, context: ActionContext = ActionContext()) {
        when (action) {
            is AppAction.Navigate -> onNavigate?.invoke(action.route, action.params)
            is AppAction.Back -> onBack?.invoke()
            is AppAction.Save -> onSave?.invoke(action.validate)
            is AppAction.Delete -> onDelete?.invoke(action.confirm)
            is AppAction.CallPlugin -> {
                scope.launch {
                    val input = ActionInput(action.params)
                    val result = pluginRegistry.dispatchAction(
                        "${action.plugin}.${action.action}",
                        input,
                    )
                    when (result) {
                        is ActionResult.Success -> {
                            // Plugin result available for onSuccess actions
                        }
                        is ActionResult.Error -> {
                            onShowSnackbar?.invoke(result.message)
                        }
                    }
                }
            }
            is AppAction.SetField -> onSetField?.invoke(action.field, action.value)
            is AppAction.OpenUrl -> onOpenUrl?.invoke(action.url)
            is AppAction.Share -> onShare?.invoke(action.data)
            is AppAction.Logout -> onLogout?.invoke(action.confirm)
            is AppAction.ShowSnackbar -> onShowSnackbar?.invoke(action.message)
            is AppAction.ShowDialog -> onShowDialog?.invoke(action.title, action.message)
            is AppAction.Refresh -> onRefresh?.invoke()
            is AppAction.SubmitForm -> onSubmitForm?.invoke()
        }
    }

    fun dispatchAll(actions: List<AppAction>, context: ActionContext = ActionContext()) {
        for (action in actions) {
            dispatch(action, context)
        }
    }
}