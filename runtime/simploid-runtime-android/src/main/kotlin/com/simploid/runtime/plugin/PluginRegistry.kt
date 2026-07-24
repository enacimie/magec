package com.simploid.runtime.plugin

import kotlinx.coroutines.flow.StateFlow

class PluginRegistry {
    private val plugins = mutableMapOf<String, String>()
    private val actions = mutableMapOf<String, ActionHandler>()
    private val components = mutableMapOf<String, PluginComponent>()
    private val functions = mutableMapOf<String, PluginFunction>()
    private val validators = mutableMapOf<String, PluginValidator>()
    private val authProviders = mutableMapOf<String, AuthProvider>()
    private val dataSources = mutableMapOf<String, DataSource>()

    fun register(pluginId: String, version: String) { plugins[pluginId] = version }
    fun isRegistered(pluginId: String): Boolean = plugins.containsKey(pluginId)
    fun registeredPlugins(): Map<String, String> = plugins.toMap()

    fun registerAction(id: String, handler: ActionHandler) { actions[id] = handler }
    fun registerComponent(id: String, component: PluginComponent) { components[id] = component }
    fun registerFunction(id: String, fn: PluginFunction) { functions[id] = fn }
    fun registerValidator(id: String, validator: PluginValidator) { validators[id] = validator }
    fun registerAuthProvider(id: String, provider: AuthProvider) { authProviders[id] = provider }
    fun registerDataSource(id: String, source: DataSource) { dataSources[id] = source }

    suspend fun dispatchAction(id: String, input: ActionInput): ActionResult {
        val handler = actions[id] ?: return ActionResult.Error("Action '$id' not found")
        return handler.execute(input)
    }

    fun getComponent(id: String): PluginComponent? = components[id]
    fun getFunction(id: String): PluginFunction? = functions[id]
    fun getValidator(id: String): PluginValidator? = validators[id]
    fun getAuthProvider(id: String): AuthProvider? = authProviders[id]
    fun getDataSource(id: String): DataSource? = dataSources[id]
}

interface ActionHandler {
    suspend fun execute(input: ActionInput): ActionResult
}

interface PluginComponent
interface PluginFunction
interface PluginValidator
interface AuthProvider
interface DataSource

data class ActionInput(val params: Map<String, Any?> = emptyMap())
sealed class ActionResult {
    data class Success(val data: Map<String, Any?>) : ActionResult()
    data class Error(val message: String) : ActionResult()
}