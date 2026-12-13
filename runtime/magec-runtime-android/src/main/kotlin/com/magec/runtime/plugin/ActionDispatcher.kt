package com.magec.runtime.plugin

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
    data class ShowSnackbar(val message: String) : AppAction()
}

data class ActionContext(
    val entityId: String? = null,
    val formValues: Map<String, Any?> = emptyMap(),
    val pluginResult: Map<String, Any?>? = null,
)

/**
 * App action dispatcher (runtime API for the app's own screens).
 *
 * Contrato de `CallPlugin`:
 * - the result (success or error) reaches [onCallResult] when it is defined;
 * - without [onCallResult], an error reports via [onShowSnackbar] (never in
 *   silence); success has nothing to chain on its own;
 * - a handler exception becomes `ActionResult.Error` - it does not
 *   escape nor kill the scope (which uses a `SupervisorJob`);
 * - [close] cancels the **own** scope; when the scope was provided by the caller
 *   (p. ej. `rememberCoroutineScope`), no se toca.
 */
class ActionDispatcher private constructor(
    private val pluginRegistry: PluginRegistry,
    private val scope: CoroutineScope,
    private val ownsScope: Boolean,
) {
    constructor(pluginRegistry: PluginRegistry) : this(
        pluginRegistry = pluginRegistry,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        ownsScope = true,
    )

    constructor(pluginRegistry: PluginRegistry, scope: CoroutineScope) : this(
        pluginRegistry = pluginRegistry,
        scope = scope,
        ownsScope = false,
    )

    var onNavigate: ((String, Map<String, String>) -> Unit)? = null
    var onBack: (() -> Unit)? = null
    var onSave: ((Boolean) -> Unit)? = null
    var onDelete: ((String?) -> Unit)? = null
    var onSetField: ((String, Any?) -> Unit)? = null
    var onOpenUrl: ((String) -> Unit)? = null
    var onShare: ((String) -> Unit)? = null
    var onShowSnackbar: ((String) -> Unit)? = null

    /** Result of each `CallPlugin` (key: plugin and short action). */
    var onCallResult: ((plugin: String, action: String, result: ActionResult) -> Unit)? = null

    fun dispatch(action: AppAction, context: ActionContext = ActionContext()) {
        when (action) {
            is AppAction.Navigate -> onNavigate?.invoke(action.route, action.params)
            is AppAction.Back -> onBack?.invoke()
            is AppAction.Save -> onSave?.invoke(action.validate)
            is AppAction.Delete -> onDelete?.invoke(action.confirm)
            is AppAction.CallPlugin -> {
                scope.launch {
                    val ref = "${action.plugin}.${action.action}"
                    val result = try {
                        pluginRegistry.dispatchAction(ref, ActionInput(action.params))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        ActionResult.Error("Plugin action '$ref' failed: ${t.message ?: t.javaClass.simpleName}")
                    }
                    val callback = onCallResult
                    if (callback != null) {
                        callback(action.plugin, action.action, result)
                    } else if (result is ActionResult.Error) {
                        onShowSnackbar?.invoke(result.message)
                    }
                }
            }
            is AppAction.SetField -> onSetField?.invoke(action.field, action.value)
            is AppAction.OpenUrl -> onOpenUrl?.invoke(action.url)
            is AppAction.Share -> onShare?.invoke(action.data)
            is AppAction.ShowSnackbar -> onShowSnackbar?.invoke(action.message)
        }
    }

    fun dispatchAll(actions: List<AppAction>, context: ActionContext = ActionContext()) {
        for (action in actions) {
            dispatch(action, context)
        }
    }

    /** Cancels the own scope (does nothing when it belongs to the caller). */
    fun close() {
        if (ownsScope) scope.cancel()
    }
}
