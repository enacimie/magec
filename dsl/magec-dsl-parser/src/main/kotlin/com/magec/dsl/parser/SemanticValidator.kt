package com.magec.dsl.parser

import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.DataConfig
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.PluginCatalog
import com.magec.dsl.model.PluginContracts
import com.magec.dsl.model.PluginSource
import com.magec.dsl.model.fieldComponents
import com.magec.dsl.model.fieldNames

data class ValidationError(
    val message: String,
    val path: String,
    val suggestion: String? = null,
)

class SemanticValidator(
    private val spec: AppSpec,
    /**
     * Packaged mini-app routes (`<miniAppId>/<screen>`), discovered
     * by the CLI reading the zip files in `assets/miniapps/` at validation: they are
     * legitimate `navigate` and tab targets because the NavGraph registers their
     * composables at startup (like the mini-app runtime does).
     */
    private val miniAppRoutes: Set<String> = emptySet(),
) {

    fun validate(): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        if (spec.schema != "1.0") {
            errors.add(
                ValidationError(
                    message = "Unsupported schema version '${spec.schema}'",
                    path = "app.yaml:schema",
                    suggestion = "Usa schema: \"1.0\".",
                )
            )
        }
        validateEntities(errors)
        validateScreens(errors)
        validateNavigation(errors)
        validateRules(errors)
        validateSecrets(errors)
        validateUseTokens(errors)
        validateSettingsRefs(errors)
        validateComputedFields(errors)
        validateAppId(errors)
        validateIdentifiers(errors)
        validatePlugins(errors)
        validatePluginScreens(errors)
        validateCallActions(errors)
        validateDialogActions(errors)
        validateChooseActions(errors)
        validateNavigateParams(errors)
        validateEventSubscriptions(errors)
        validateFieldComponents(errors)
        validatePermissionActions(errors)
        validateIcons(errors)
        validateNavigationActions(errors)
        validateListAndDashboard(errors)
        validateSettings(errors)
        validateDataConfig(errors)
        validateActionConfirm(errors)
        return errors
    }

    // ─── confirm (T15) ───────────────────────────────────────────────────

    /**
     * `confirm` is wired as a real dialog ONLY on delete, call,
     * requestPermission, set and back (and navigate outside lists, where it is the
     * FAB). Everywhere else it would be a decorative string that confirms nothing: it
     * is rejected here (zero-stub policy) instead of being silently ignored.
     */
    private fun validateActionConfirm(errors: MutableList<ValidationError>) {
        val wiredButtons = setOf(
            com.magec.dsl.model.ActionType.DELETE,
            com.magec.dsl.model.ActionType.CALL,
            com.magec.dsl.model.ActionType.REQUEST_PERMISSION,
            com.magec.dsl.model.ActionType.SET,
            com.magec.dsl.model.ActionType.BACK,
        )
        for ((screenName, screen) in spec.screens) {
            val buttonAllowed = when (screen.type) {
                com.magec.dsl.model.ScreenType.LIST -> emptySet()
                com.magec.dsl.model.ScreenType.DETAIL -> wiredButtons + com.magec.dsl.model.ActionType.NAVIGATE
                else -> wiredButtons
            }
            fun reject(action: com.magec.dsl.model.Action, path: String, where: String) {
                errors.add(
                    ValidationError(
                        message = "Action 'confirm' is not wired for '${action.type?.name?.lowercase() ?: "null"}' $where",
                        path = "$path.confirm",
                        suggestion = "Use confirm on delete/call/requestPermission/set/back buttons (navigate too, outside list " +
                            "screens); in chains, onSave and event branches it would be a decorative string.",
                    )
                )
            }
            fun checkChain(action: com.magec.dsl.model.Action, path: String, rootAllowed: Boolean, rootType: com.magec.dsl.model.ActionType?) {
                // rootAllowed=true marks the root node whose confirm the caller already
                // validated (e.g. delete in onDelete). Descendants are
                // always chains: there confirm is not wired.
                if (!rootAllowed && action.confirm != null) reject(action, path, "inside a chain")
                action.onSuccess?.forEachIndexed { k, a -> checkChain(a, "$path.onSuccess[$k]", rootAllowed = false, rootType = null) }
                action.onError?.forEachIndexed { k, a -> checkChain(a, "$path.onError[$k]", rootAllowed = false, rootType = null) }
                action.thenActions?.forEachIndexed { k, a -> checkChain(a, "$path.then[$k]", rootAllowed = false, rootType = null) }
                action.elseActions?.forEachIndexed { k, a -> checkChain(a, "$path.else[$k]", rootAllowed = false, rootType = null) }
            }
            screen.actions.forEachIndexed { idx, action ->
                if (action.confirm != null && action.type !in buttonAllowed) {
                    reject(action, "app.yaml:screens.$screenName.actions[$idx]",
                        "on '${screen.type.name.lowercase()}' screens")
                }
                checkChain(action, "app.yaml:screens.$screenName.actions[$idx]", rootAllowed = true, rootType = action.type)
            }
            // In onSave every action is root of the save button, but the
            // save confirmation dialog does not exist (save fires and
            // navigates): any confirm there would be decorative -> it is rejected.
            screen.onSave?.forEachIndexed { k, action ->
                checkChain(action, "app.yaml:screens.$screenName.onSave[$k]", rootAllowed = false, rootType = null)
            }
            screen.onDelete?.forEachIndexed { k, action ->
                // The form's delete button lives in onDelete and DOES honor
                // confirm; only confirm on other types or nested is rejected.
                if (action.confirm != null && action.type != com.magec.dsl.model.ActionType.DELETE) {
                    reject(action, "app.yaml:screens.$screenName.onDelete[$k]", "in onDelete")
                }
                checkChain(action, "app.yaml:screens.$screenName.onDelete[$k]", rootAllowed = true, rootType = action.type)
            }
            screen.events.forEachIndexed { k, sub ->
                sub.onEvent.forEachIndexed { m, action ->
                    checkChain(action, "app.yaml:screens.$screenName.events[$k].onEvent[$m]", rootAllowed = false, rootType = null)
                }
            }
        }
    }

    // ─── Acciones type: call (F2) ────────────────────────────────────────

    private val resultTemplateRegex = Regex("\\$\\{result\\.([A-Za-z0-9_]+)}")
    private val eventTemplateRegex = Regex("\\$\\{event\\.[A-Za-z0-9_]+}")

    /** Types allowed inside onSuccess/onError of a call. */
    private val chainActionTypes = setOf(
        com.magec.dsl.model.ActionType.CALL,
        com.magec.dsl.model.ActionType.SET,
        com.magec.dsl.model.ActionType.NAVIGATE,
        com.magec.dsl.model.ActionType.BACK,
        com.magec.dsl.model.ActionType.OPEN_URL,
        com.magec.dsl.model.ActionType.SHARE,
        com.magec.dsl.model.ActionType.SHOW_SNACKBAR,
        com.magec.dsl.model.ActionType.SHOW_DIALOG,
        com.magec.dsl.model.ActionType.IF,
    )

    /** Operators accepted by `if.op` (same set as `ConditionEval`). */
    private val conditionOperators = setOf(
        "eq", "neq", "gt", "gte", "lt", "lte",
        "contains", "startsWith", "endsWith", "matches",
        "isBlank", "isNotEmpty", "isNull", "isNotNull",
    )

    /** Operators that do not need a right operand. */
    private val unaryConditionOperators = setOf("isBlank", "isNotEmpty", "isNull", "isNotNull")

    private val callCapableScreenTypes = setOf(
        com.magec.dsl.model.ScreenType.DETAIL,
        com.magec.dsl.model.ScreenType.FORM,
        com.magec.dsl.model.ScreenType.WIZARD,
    )


    /** Exact YAML name of an action (the @SerialName, not the enum). */
    private fun actionName(action: com.magec.dsl.model.ActionType): String = when (action) {
        com.magec.dsl.model.ActionType.NAVIGATE -> "navigate"
        com.magec.dsl.model.ActionType.BACK -> "back"
        com.magec.dsl.model.ActionType.SAVE -> "save"
        com.magec.dsl.model.ActionType.DELETE -> "delete"
        com.magec.dsl.model.ActionType.CALL -> "call"
        com.magec.dsl.model.ActionType.SET -> "set"
        com.magec.dsl.model.ActionType.OPEN_URL -> "openUrl"
        com.magec.dsl.model.ActionType.SHARE -> "share"
        com.magec.dsl.model.ActionType.SHOW_SNACKBAR -> "showSnackbar"
        com.magec.dsl.model.ActionType.SHOW_DIALOG -> "showDialog"
        com.magec.dsl.model.ActionType.SHOW_CHOOSE -> "showChoose"
        com.magec.dsl.model.ActionType.REQUEST_PERMISSION -> "requestPermission"
        com.magec.dsl.model.ActionType.IF -> "if"
    }

    private fun validateCallActions(errors: MutableList<ValidationError>) {
        for ((screenName, screen) in spec.screens) {
            val basePath = "app.yaml:screens.$screenName"
            val entity = screen.entity?.let { spec.entities[it] }
            val declared = spec.plugins.map { it.id }.toSet()

            screen.actions.forEachIndexed { index, action ->
                val path = "$basePath.actions[$index]"
                if (action.type == com.magec.dsl.model.ActionType.CALL) {
                    if (screen.type !in callCapableScreenTypes) {
                        errors.add(
                            ValidationError(
                                message = "Actions of type 'call' are not supported on '${screen.type.name.lowercase()}' screens yet",
                                path = path,
                                suggestion = "Use them on detail, form or wizard screens (list/dashboard/settings coming later).",
                            )
                        )
                    }
                    validateCallRef(action, path, declared, errors)
                    val keys = resultKeysOf(action)
                    validateChain(action.onSuccess, "$path.onSuccess", screen, entity, declared, errors, resultKeys = keys)
                    validateChain(action.onError, "$path.onError", screen, entity, declared, errors, resultKeys = keys)
                } else if (action.type == com.magec.dsl.model.ActionType.REQUEST_PERMISSION) {
                    // Ramas granted/denied validadas en validatePermissionActions;
                    // scopeless templates are rejected by the unconditional check
                    // below (only once).
                } else {
                    if (action.plugin != null || action.action != null) {
                        errors.add(
                            ValidationError(
                                message = "'plugin'/'action' are only valid on actions of type 'call'",
                                path = path,
                                suggestion = "Add type: call or remove those fields.",
                            )
                        )
                    }
                    if (action.onSuccess != null || action.onError != null) {
                        errors.add(
                            ValidationError(
                                message = "'onSuccess'/'onError' are only valid on actions of type 'call' or 'requestPermission' (granted/denied branches)",
                                path = path,
                                suggestion = "Add type: call or type: requestPermission to the action or move the chained actions elsewhere.",
                            )
                        )
                    }
                }
                checkNoResultTemplates(action, path, allowed = false, errors)
            }

            // T11: onSave/onDelete DO run `call` chains after the
            // save/delete (previously blocked): the screen waits until they
            // finish before returning. `set` in those chains is rejected
            // because the screen is destroyed and the value would be lost.
            for ((listName, list) in listOf("onSave" to screen.onSave, "onDelete" to screen.onDelete)) {
                list.orEmpty().forEachIndexed { index, action ->
                    val path = "$basePath.$listName[$index]"
                    if (action.type == com.magec.dsl.model.ActionType.CALL) {
                        validateCallRef(action, path, declared, errors)
                        val keys = resultKeysOf(action)
                        validateChain(action.onSuccess, "$path.onSuccess", screen, entity, declared, errors, resultKeys = keys)
                        validateChain(action.onError, "$path.onError", screen, entity, declared, errors, resultKeys = keys)
                        findNestedActionType(action, com.magec.dsl.model.ActionType.SET)?.let { where ->
                            errors.add(
                                ValidationError(
                                    message = "'set' inside $listName chains writes a field the screen leaves immediately (value lost)",
                                    path = "$path.$where",
                                    suggestion = "Quita el set: tras guardarse el registro, el destino es otra pantalla.",
                                )
                            )
                        }
                    }
                    checkNoResultTemplates(action, path, allowed = false, errors)
                }
            }
        }
    }

    /** Finds a nested action type in chains; returns its relative path. */
    private fun findNestedActionType(
        action: com.magec.dsl.model.Action,
        type: com.magec.dsl.model.ActionType,
        prefix: String = "",
    ): String? {
        val groups = listOf(
            "onSuccess" to action.onSuccess,
            "onError" to action.onError,
            "then" to action.thenActions,
            "else" to action.elseActions,
        )
        for ((name, list) in groups) {
            for ((i, child) in (list ?: emptyList()).withIndex()) {
                val path = if (prefix.isEmpty()) "$name[$i]" else "$prefix.$name[$i]"
                if (child.type == type) return path
                findNestedActionType(child, type, path)?.let { return it }
            }
        }
        return null
    }

    private fun validateCallRef(
        action: com.magec.dsl.model.Action,
        path: String,
        declared: Set<String>,
        errors: MutableList<ValidationError>,
    ) {
        val pluginId = action.plugin
        val actionId = action.action
        if (pluginId.isNullOrBlank() || actionId.isNullOrBlank()) {
            errors.add(
                ValidationError(
                    message = "Action of type 'call' requires 'plugin' and 'action'",
                    path = path,
                    suggestion = "Example: {type: call, plugin: tts, action: speak, params: {text: \"Hola\"}}",
                )
            )
            return
        }
        val entry = PluginCatalog.find(pluginId)
        when {
            entry == null -> errors.add(
                ValidationError(
                    message = "Action references unknown plugin '$pluginId'",
                    path = path,
                    suggestion = "Known plugins: ${PluginCatalog.ids.joinToString(", ")}.",
                )
            )
            pluginId !in declared -> errors.add(
                ValidationError(
                    message = "Action uses plugin '$pluginId' which is not declared in plugins:",
                    path = path,
                    suggestion = "Add '- id: $pluginId' to plugins: — plugins are compiled in only when declared.",
                )
            )
            actionId !in entry.actions -> errors.add(
                ValidationError(
                    message = "Plugin '$pluginId' has no action '$actionId'",
                    path = path,
                    suggestion = "Available actions of '$pluginId': ${entry.actions.joinToString(", ")}.",
                )
            )
            else -> {
                // A parameter the implementation never reads is silently dropped:
                // in the trials an invented `alarms.schedule` key produced a
                // reminder without the intended text and no error at all. The
                // accepted names are derived from the runtime source, so this
                // rejects the typo and keeps working when the plugin evolves.
                val known = PluginContracts.params(pluginId, actionId)
                if (known != null) {
                    val given = action.params.orEmpty().keys
                    val unknown = given.filter { it !in known }.sorted()
                    if (unknown.isNotEmpty()) {
                        errors.add(
                            ValidationError(
                                message = "Plugin action '$pluginId.$actionId' does not read " +
                                    "parameter(s): ${unknown.joinToString(", ")}",
                                path = "$path.params",
                                suggestion = "Parameters of '$pluginId.$actionId': " +
                                    (if (known.isEmpty()) "(this action takes none)" else known.joinToString(", ")) +
                                    ". An unread key is dropped at runtime.",
                            )
                        )
                    }
                }
            }
        }
    }

    /**
     * `showDialog` needs a `message` (the body text); a title and a dismiss
     * label are optional. Walks buttons, chains and event subscriptions.
     */
    private fun validateDialogActions(errors: MutableList<ValidationError>) {
        fun walk(action: com.magec.dsl.model.Action, path: String) {
            if (action.type == com.magec.dsl.model.ActionType.SHOW_DIALOG && action.message.isNullOrBlank()) {
                errors.add(
                    ValidationError(
                        message = "'showDialog' requires 'message'",
                        path = path,
                        suggestion = "Example: {type: showDialog, title: \"Aviso\", message: \"Texto del aviso\"}",
                    )
                )
            }
            action.onSuccess?.forEachIndexed { i, a -> walk(a, "$path.onSuccess[$i]") }
            action.onError?.forEachIndexed { i, a -> walk(a, "$path.onError[$i]") }
            action.thenActions?.forEachIndexed { i, a -> walk(a, "$path.then[$i]") }
            action.elseActions?.forEachIndexed { i, a -> walk(a, "$path.else[$i]") }
        }
        for ((screenName, screen) in spec.screens) {
            screen.actions?.forEachIndexed { i, a ->
                walk(a, "app.yaml:screens.$screenName.actions[$i]")
            }
            screen.events.forEachIndexed { i, sub ->
                sub.onEvent.forEachIndexed { j, a ->
                    walk(a, "app.yaml:screens.$screenName.events[$i].onEvent[$j]")
                }
            }
        }
    }

    /**
     * `navigate` actions may carry `params` only to a `type: plugin` screen
     * that declares those keys (dynamic plugin-screen params). Anything else
     * is a blocking error instead of silently dropping the values.
     */
    private fun validateNavigateParams(errors: MutableList<ValidationError>) {
        fun walk(action: com.magec.dsl.model.Action, path: String, entity: com.magec.dsl.model.Entity?) {
            val params = action.params
            val isNavigate = action.type == com.magec.dsl.model.ActionType.NAVIGATE
            if (action.resultField != null && !isNavigate) {
                errors.add(
                    ValidationError(
                        message = "'resultField' is only valid on 'navigate' actions",
                        path = path,
                        suggestion = "Use resultField on a navigate action that targets a plugin screen.",
                    )
                )
            }
            if (isNavigate && (!params.isNullOrEmpty() || action.resultField != null)) {
                val route = action.route
                val target = route?.let { spec.screens[it] }
                when {
                    target == null -> errors.add(
                        ValidationError(
                            message = "'navigate' params target '$route' is not a declared screen",
                            path = path,
                            suggestion = "Point the route at a screen declared in app.yaml.",
                        )
                    )
                    target.type != com.magec.dsl.model.ScreenType.PLUGIN -> errors.add(
                        ValidationError(
                            message = "'navigate' params are only supported for 'type: plugin' screens ('$route' is ${target.type?.name?.lowercase()})",
                            path = path,
                            suggestion = "Remove the params or target a plugin screen that declares them.",
                        )
                    )
                    else -> {
                        val unknown = params.orEmpty().keys - target.params.keys
                        if (unknown.isNotEmpty()) {
                            errors.add(
                                ValidationError(
                                    message = "Unknown params ${unknown.joinToString(", ")} for plugin screen '$route'",
                                    path = path,
                                    suggestion = "Declared params of '$route': ${target.params.keys.joinToString(", ").ifEmpty { "(none)" }}.",
                                )
                            )
                        }
                        val field = action.resultField
                        if (field != null && (entity == null || entity.fields[field] == null)) {
                            errors.add(
                                ValidationError(
                                    message = "'resultField' targets unknown field '$field'",
                                    path = path,
                                    suggestion = if (entity == null) {
                                        "The screen has no entity; the returned value cannot be stored."
                                    } else {
                                        "Fields of '${spec.screens[route]?.entity}': ${entity.fields.keys.joinToString(", ")}."
                                    },
                                )
                            )
                        }
                    }
                }
            }
            action.onSuccess?.forEachIndexed { i, a -> walk(a, "$path.onSuccess[$i]", entity) }
            action.onError?.forEachIndexed { i, a -> walk(a, "$path.onError[$i]", entity) }
            action.thenActions?.forEachIndexed { i, a -> walk(a, "$path.then[$i]", entity) }
            action.elseActions?.forEachIndexed { i, a -> walk(a, "$path.else[$i]", entity) }
        }
        for ((screenName, screen) in spec.screens) {
            val entity = screen.entity?.let { spec.entities[it] }
            screen.actions?.forEachIndexed { i, a ->
                walk(a, "app.yaml:screens.$screenName.actions[$i]", entity)
            }
            screen.events.forEachIndexed { i, sub ->
                sub.onEvent.forEachIndexed { j, a ->
                    walk(a, "app.yaml:screens.$screenName.events[$i].onEvent[$j]", entity)
                }
            }
        }
    }

    /**
     * `showChoose` (button-only): requires a `message` and exactly two
     * non-empty `options`; its `then`/`else` branches are validated as chains.
     */
    private fun validateChooseActions(errors: MutableList<ValidationError>) {
        val declared = spec.plugins.map { it.id }.toSet()
        for ((screenName, screen) in spec.screens) {
            val entity = screen.entity?.let { spec.entities[it] }
            screen.actions?.forEachIndexed { i, action ->
                if (action.type != com.magec.dsl.model.ActionType.SHOW_CHOOSE) return@forEachIndexed
                val path = "app.yaml:screens.$screenName.actions[$i]"
                val options = action.options
                if (options == null || options.size != 2 || options.any { it.isBlank() }) {
                    errors.add(
                        ValidationError(
                            message = "'showChoose' requires exactly two non-empty 'options'",
                            path = path,
                            suggestion = "Example: {type: showChoose, message: \"…\", options: [\"Sí\", \"No\"], then: [...], else: [...]}",
                        )
                    )
                }
                if (action.message.isNullOrBlank()) {
                    errors.add(
                        ValidationError(
                            message = "'showChoose' requires 'message'",
                            path = path,
                            suggestion = "The message is the question shown above the two buttons.",
                        )
                    )
                }
                validateChain(action.thenActions, "$path.then", screen, entity, declared, errors, depth = 1, allowResult = false)
                validateChain(action.elseActions, "$path.else", screen, entity, declared, errors, depth = 1, allowResult = false)
            }
        }
    }

    /** Result keys the enclosing call can return (null = not derivable, so unchecked). */
    private fun resultKeysOf(action: com.magec.dsl.model.Action): Set<String>? =
        if (action.type == com.magec.dsl.model.ActionType.CALL && action.plugin != null && action.action != null)
            PluginContracts.results(action.plugin!!, action.action!!)
        else null

    private fun validateChain(
        actions: List<com.magec.dsl.model.Action>?,
        path: String,
        screen: com.magec.dsl.model.Screen,
        entity: com.magec.dsl.model.Entity?,
        declared: Set<String>,
        errors: MutableList<ValidationError>,
        depth: Int = 1,
        /** `${result.x}`: only with a result in scope (inside onSuccess/onError). */
        allowResult: Boolean = true,
        /** `${event.x}`: only inside a subscription's onEvent. */
        allowEvent: Boolean = false,
        /**
         * Keys the enclosing `call` can return (null = unknown, so no key is
         * rejected). Nested chains take the keys of their own call, matching the
         * generated code where `${result}` always refers to the innermost result.
         */
        resultKeys: Set<String>? = null,
    ) {
        actions.orEmpty().forEachIndexed { index, action ->
            val actionPath = "$path[$index]"
            if (action.type !in chainActionTypes) {
                errors.add(
                    ValidationError(
                        message = "Action type '${action.type?.name?.lowercase() ?: "null"}' is not supported inside onSuccess/onError yet",
                        path = actionPath,
                        suggestion = "Allowed: ${chainActionTypes.joinToString(", ") { actionName(it) }}.",
                    )
                )
            }
            // Nested chains are real (the codegen emits one scope per
            // level: pluginResult0 -> pluginResult1 -> ...). Only `call` is
            // asynchronous and produces `${result.x}`, so callbacks only make
            // sense there; and depth is capped so a recursive
            // YAML does not generate unreadable code.
            if (action.onSuccess != null || action.onError != null) {
                when {
                    action.type != com.magec.dsl.model.ActionType.CALL -> errors.add(
                        ValidationError(
                            message = "onSuccess/onError are only supported on 'call' actions",
                            path = actionPath,
                            suggestion = "Remove the callbacks: '${action.type?.name?.lowercase()}' has no result and no failure path.",
                        )
                    )
                    depth >= MAX_CHAIN_DEPTH -> errors.add(
                        ValidationError(
                            message = "Chain nested deeper than $MAX_CHAIN_DEPTH levels",
                            path = actionPath,
                            suggestion = "Flatten the chain: each onSuccess/onError level adds a scope to the generated code.",
                        )
                    )
                    else -> {
                        val innerKeys = resultKeysOf(action)
                        validateChain(action.onSuccess, "$actionPath.onSuccess", screen, entity, declared, errors, depth + 1, allowResult = true, allowEvent = allowEvent, resultKeys = innerKeys)
                        validateChain(action.onError, "$actionPath.onError", screen, entity, declared, errors, depth + 1, allowResult = true, allowEvent = allowEvent, resultKeys = innerKeys)
                    }
                }
            }
            if (action.type == com.magec.dsl.model.ActionType.IF) {
                val op = action.op?.trim().orEmpty()
                when {
                    action.left.isNullOrBlank() -> errors.add(
                        ValidationError(
                            message = "'if' requires 'left'",
                            path = actionPath,
                            suggestion = "Example: {type: if, left: \"\${event.x}\", op: gt, right: \"5\", then: [...]}",
                        )
                    )
                    op.isEmpty() || op !in conditionOperators -> errors.add(
                        ValidationError(
                            message = "'if.op' must be one of: ${conditionOperators.joinToString(", ")}",
                            path = actionPath,
                            suggestion = "Got '${action.op ?: "null"}'.",
                        )
                    )
                    op !in unaryConditionOperators && action.right == null -> errors.add(
                        ValidationError(
                            message = "'if' with op '$op' requires 'right'",
                            path = actionPath,
                            suggestion = "Add the right operand (literal, =SEL, \${result.x} or \${event.x}).",
                        )
                    )
                    depth >= MAX_CHAIN_DEPTH -> errors.add(
                        ValidationError(
                            message = "Chain nested deeper than $MAX_CHAIN_DEPTH levels",
                            path = actionPath,
                            suggestion = "Flatten the chain: each level adds a scope to the generated code.",
                        )
                    )
                    else -> {
                        validateChain(action.thenActions, "$actionPath.then", screen, entity, declared, errors, depth + 1, allowResult = true, allowEvent = allowEvent)
                        validateChain(action.elseActions, "$actionPath.else", screen, entity, declared, errors, depth + 1, allowResult = true, allowEvent = allowEvent)
                    }
                }
            }
            when (action.type) {
                com.magec.dsl.model.ActionType.CALL -> {
                    validateCallRef(action, actionPath, declared, errors)
                    checkNoResultTemplates(action, actionPath, allowed = allowResult, allowEvent = allowEvent, errors = errors, resultKeys = resultKeys)
                }
                com.magec.dsl.model.ActionType.SET -> {
                    val field = action.field
                    if (field.isNullOrBlank()) {
                        errors.add(
                            ValidationError(
                                message = "Chained 'set' requires 'field'",
                                path = actionPath,
                                suggestion = "Example: {type: set, field: response, value: \"\${result.text}\"}",
                            )
                        )
                    } else if (entity == null || entity.fields[field] == null) {
                        errors.add(
                            ValidationError(
                                message = "Chained 'set' targets unknown field '$field'",
                                path = actionPath,
                                suggestion = if (entity == null) {
                                    "The screen has no entity; 'set' cannot store values here."
                                } else {
                                    "Fields of '${screen.entity}': ${entity.fields.keys.joinToString(", ")}."
                                },
                            )
                        )
                    } else if (entity.fields[field]?.computed != null) {
                        errors.add(
                            ValidationError(
                                message = "Chained 'set' cannot write computed field '$field'",
                                path = actionPath,
                                suggestion = "Computed fields are read-only getters.",
                            )
                        )
                    }
                    checkNoResultTemplates(action, actionPath, allowed = allowResult, allowEvent = allowEvent, errors = errors, resultKeys = resultKeys)
                }
                else -> checkNoResultTemplates(action, actionPath, allowed = allowResult, allowEvent = allowEvent, errors = errors, resultKeys = resultKeys)
            }
        }
    }

    /**
     * `${result.<key>}` only makes sense inside onSuccess/onError, and
     * `${event.<key>}` only inside a subscription's onEvent.
     * Any other `${...}` is an error (there is no template engine).
     */
    private fun checkNoResultTemplates(
        action: com.magec.dsl.model.Action,
        path: String,
        allowed: Boolean,
        errors: MutableList<ValidationError>,
        allowEvent: Boolean = false,
        resultKeys: Set<String>? = null,
    ) {
        val values = buildList {
            action.value?.let { add(it) }
            action.message?.let { add(it) }
            action.params.orEmpty().values.forEach { add(it) }
            action.url?.let { add(it) }
            action.data?.let { add(it) }
            action.left?.let { add(it) }
            action.right?.let { add(it) }
        }
        for (value in values) {
            val placeholders = Regex("\\$\\{[^}]*}").findAll(value).map { it.value }.toList()
            for (placeholder in placeholders) {
                val isResult = resultTemplateRegex.matches(placeholder)
                val isEvent = eventTemplateRegex.matches(placeholder)
                if (!isResult && !isEvent) {
                    errors.add(
                        ValidationError(
                            message = "Unsupported placeholder '$placeholder'",
                            path = path,
                            suggestion = "Only \${result.<key>} is supported (and only inside onSuccess/onError), " +
                                "and \${event.<key>} (and only inside onEvent of an event subscription).",
                        )
                    )
                } else if (isResult && !allowed) {
                    errors.add(
                        ValidationError(
                            message = "'$placeholder' can only be used inside onSuccess/onError of a call",
                            path = path,
                            suggestion = "Move the value to a chained action of the call.",
                        )
                    )
                } else if (isResult && allowed && resultKeys != null && resultKeys.isNotEmpty()) {
                    val key = resultTemplateRegex.matchEntire(placeholder)?.groupValues?.get(1)?.trim()
                    if (key != null && key !in resultKeys) {
                        errors.add(
                            ValidationError(
                                message = "The call in scope never returns '$key' (\${$key} would be empty)",
                                path = path,
                                suggestion = "Keys returned by the enclosing call: ${resultKeys.joinToString(", ")}.",
                            )
                        )
                    }
                } else if (isEvent && !allowEvent) {
                    errors.add(
                        ValidationError(
                            message = "'$placeholder' can only be used inside onEvent of an event subscription",
                            path = path,
                            suggestion = "Move the value to the onEvent chain of an 'events:' subscription.",
                        )
                    )
                }
            }
        }
    }

    // ─── Suscripciones a eventos (F3) ──────────────────────────────────────

    /** Screens with the action runtime (the only ones that can subscribe). */
    private val eventCapableScreenTypes = setOf(
        com.magec.dsl.model.ScreenType.DETAIL,
        com.magec.dsl.model.ScreenType.FORM,
        com.magec.dsl.model.ScreenType.WIZARD,
    )

    /** Range of `throttleMs` (0 = every event). */
    private val throttleRange = 0L..60_000L

    /** `sensors.motion` requires sampling: without it the chain would run at sensor rate. */
    private val throttledEvents = setOf("sensors.motion", "sound.level")

    // ─── Componentes embebidos (F4) ──────────────────────────────────────

    private fun validateFieldComponents(errors: MutableList<ValidationError>) {
        val declared = spec.plugins.map { it.id }.toSet()
        for ((screenName, screen) in spec.screens) {
            if (screen.type != com.magec.dsl.model.ScreenType.FORM &&
                screen.type != com.magec.dsl.model.ScreenType.DETAIL &&
                screen.type != com.magec.dsl.model.ScreenType.WIZARD
            ) {
                if (screen.fieldComponents.isNotEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Embedded components are not supported on '${screen.type.name.lowercase()}' screens yet",
                            path = "app.yaml:screens.$screenName.fields",
                            suggestion = "Use them in form, detail or wizard 'fields:'.",
                        )
                    )
                }
                continue
            }
            val entity = screen.entity?.let { spec.entities[it] }
            // Nombres planos desconocidos: antes se silenciaban en codegen
            // (mapNotNull); now they fail with a suggestion.
            if (entity != null) {
                screen.fieldNames.forEachIndexed { index, name ->
                    if (entity.fields[name] == null) {
                        errors.add(
                            ValidationError(
                                message = "Screen '$screenName' references unknown field '$name'",
                                path = "app.yaml:screens.$screenName.fields[$index]",
                                suggestion = "Fields of '${screen.entity}': ${entity.fields.keys.joinToString(", ")}.",
                            )
                        )
                    }
                }
            }
            val basePath = "app.yaml:screens.$screenName.fields"
            if (entity == null) {
                if (screen.fieldComponents.isNotEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Screen '$screenName' uses components but has no entity to bind them to",
                            path = basePath,
                            suggestion = "Add 'entity: <Name>' to the screen.",
                        )
                    )
                }
                continue
            }
            screen.fields.forEachIndexed { index, entry ->
                val ref = entry as? com.magec.dsl.model.FieldRef.Component ?: return@forEachIndexed
                val component = ref.component
                val path = "$basePath[$index]"
                val pluginId = component.plugin?.trim().orEmpty()
                val componentId = component.component?.trim().orEmpty()
                if (pluginId.isEmpty() || componentId.isEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Embedded component requires 'plugin' and 'component'",
                            path = path,
                            suggestion = "Example: {component: {plugin: palette, component: swatches, props: {field: color}}}",
                        )
                    )
                    return@forEachIndexed
                }
                val fullId = "$pluginId/$componentId"
                val found = PluginCatalog.findComponent(fullId)
                when {
                    PluginCatalog.find(pluginId) == null -> errors.add(
                        ValidationError(
                            message = "Embedded component references unknown plugin '$pluginId'",
                            path = path,
                            suggestion = "Known plugins: ${PluginCatalog.ids.joinToString(", ")}.",
                        )
                    )
                    pluginId !in declared -> errors.add(
                        ValidationError(
                            message = "Embedded component uses plugin '$pluginId' which is not declared in plugins:",
                            path = path,
                            suggestion = "Add '- id: $pluginId' to plugins: — plugins are compiled in only when declared.",
                        )
                    )
                    found == null -> errors.add(
                        ValidationError(
                            message = "Plugin '$pluginId' has no component '$componentId'",
                            path = path,
                            suggestion = "Available components: ${PluginCatalog.componentIds().joinToString(", ")}.",
                        )
                    )
                    else -> {
                        val (_, entry) = found
                        val field = component.props["field"]?.trim().orEmpty()
                        if (field.isEmpty()) {
                            errors.add(
                                ValidationError(
                                    message = "Embedded component '$fullId' requires a 'field' prop",
                                    path = path,
                                    suggestion = "Add props: {field: <entity field>} so the selection is written somewhere.",
                                )
                            )
                        } else if (entity.fields[field] == null) {
                            errors.add(
                                ValidationError(
                                    message = "Embedded component '$fullId' targets unknown field '$field'",
                                    path = path,
                                    suggestion = "Fields of '${screen.entity}': ${entity.fields.keys.joinToString(", ")}.",
                                )
                            )
                        } else if (entity.fields[field]?.computed != null) {
                            errors.add(
                                ValidationError(
                                    message = "Embedded component '$fullId' cannot write computed field '$field'",
                                    path = path,
                                    suggestion = "Computed fields are read-only getters.",
                                )
                            )
                        } else if (screen.type == com.magec.dsl.model.ScreenType.WIZARD &&
                            field !in screen.steps.values.flatten() + screen.fieldNames
                        ) {
                            errors.add(
                                ValidationError(
                                    message = "Embedded component '$fullId' targets '$field', which the wizard never shows",
                                    path = path,
                                    suggestion = "Add '$field' to a step (or to 'fields:') so the component renders with its field.",
                                )
                            )
                        }
                        val unknownProps = component.props.keys - entry.props.toSet()
                        if (unknownProps.isNotEmpty()) {
                            errors.add(
                                ValidationError(
                                    message = "Embedded component '$fullId' does not understand props: ${unknownProps.joinToString(", ")}",
                                    path = path,
                                    suggestion = "Allowed props: ${entry.props.joinToString(", ")}.",
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // ─── Permisos runtime (F5) ────────────────────────────────────────────

    private val permissionCapableScreenTypes = setOf(
        com.magec.dsl.model.ScreenType.DETAIL,
        com.magec.dsl.model.ScreenType.FORM,
        com.magec.dsl.model.ScreenType.WIZARD,
    )

    private fun validatePermissionActions(errors: MutableList<ValidationError>) {
        // What the generated manifest will declare: use: tokens covering
        // every requestable permission + permissions of declared plugins.
        // Without the declaration the system dialog would never appear.
        val useCovered = com.magec.dsl.model.KnownPermissions.manifests()
            .filter { manifest ->
                com.magec.dsl.model.KnownPermissions.coveringUseTokens(manifest)
                    .any { it in spec.use }
            }.toSet()
        val pluginCovered = spec.plugins
            .mapNotNull { com.magec.dsl.model.PluginCatalog.find(it.id) }
            .flatMap { it.permissions }
            .toSet()
        val declaredManifests = useCovered + pluginCovered
        val declaredPlugins = spec.plugins.map { it.id }.toSet()

        for ((screenName, screen) in spec.screens) {
            screen.actions.forEachIndexed { index, action ->
                if (action.type != com.magec.dsl.model.ActionType.REQUEST_PERMISSION) return@forEachIndexed
                val path = "app.yaml:screens.$screenName.actions[$index]"
                if (screen.type !in permissionCapableScreenTypes) {
                    errors.add(
                        ValidationError(
                            message = "Actions of type 'requestPermission' are not supported on '${screen.type.name.lowercase()}' screens yet",
                            path = path,
                            suggestion = "Use them on detail, form or wizard screens.",
                        )
                    )
                    return@forEachIndexed
                }
                val raw = action.permission?.trim().orEmpty()
                if (raw.isEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "'requestPermission' requires 'permission'",
                            path = path,
                            suggestion = "Short names: ${com.magec.dsl.model.KnownPermissions.shortNames().joinToString(", ")}.",
                        )
                    )
                    return@forEachIndexed
                }
                val entry = com.magec.dsl.model.KnownPermissions.resolve(raw)
                if (entry == null) {
                    if (com.magec.dsl.model.KnownPermissions.looksLikeManifest(raw)) {
                        errors.add(
                            ValidationError(
                                message = "'$raw' cannot be requested at runtime",
                                path = path,
                                suggestion = "Install-time permissions (INTERNET, VIBRATE, …) are auto-granted — no dialog exists for them. " +
                                    "Requestable: ${com.magec.dsl.model.KnownPermissions.manifests().joinToString(", ")}.",
                            )
                        )
                    } else {
                        errors.add(
                            ValidationError(
                                message = "Unknown permission '$raw'",
                                path = path,
                                suggestion = "Short names: ${com.magec.dsl.model.KnownPermissions.shortNames().joinToString(", ")}; " +
                                    "or a requestable android.permission.* literal.",
                            )
                        )
                    }
                    return@forEachIndexed
                }
                if (entry.manifest !in declaredManifests) {
                    val tokens = com.magec.dsl.model.KnownPermissions.coveringUseTokens(entry.manifest)
                    val providers = com.magec.dsl.model.PluginCatalog.entries
                        .filter { entry.manifest in it.permissions }
                        .map { it.id }
                    errors.add(
                        ValidationError(
                            message = "Permission '${entry.manifest}' would not be declared in AndroidManifest — the system dialog would never appear (always denied)",
                            path = path,
                            suggestion = if (tokens.isNotEmpty()) {
                                "Add '${tokens.first()}' to use: [...] in app.yaml."
                            } else {
                                "Declare a plugin that provides it (${providers.joinToString(", ")}) " +
                                    "— plugins are compiled in only when declared."
                            },
                        )
                    )
                }
                if (action.plugin != null || action.action != null) {
                    errors.add(
                        ValidationError(
                            message = "'plugin'/'action' are only valid on actions of type 'call'",
                            path = path,
                            suggestion = "requestPermission targets a permission, not a plugin action.",
                        )
                    )
                }
                // Granted/denied branches: same vocabulary as onSuccess/onError
                // of call, but without `${result.x}` or `${event.x}` in scope
                // (the permission produces no map.)
                validateChain(
                    action.onSuccess, "$path.onSuccess", screen,
                    screen.entity?.let { spec.entities[it] }, declaredPlugins, errors,
                    allowResult = false, allowEvent = false,
                )
                validateChain(
                    action.onError, "$path.onError", screen,
                    screen.entity?.let { spec.entities[it] }, declaredPlugins, errors,
                    allowResult = false, allowEvent = false,
                )
            }
        }
    }

    // ─── Iconos (B8) ─────────────────────────────────────────────────────

    /**
     * An icon not in the catalog is capitalized as-is (any
     * material-extended icon is valid), but an unknown `snake_case`
     * (`arrow_up` -> `Arrow_up`) or a name that is not a Kotlin identifier
     * would only fail in kotlinc: they are rejected here with the names
     * documentados.
     */
    private fun validateIcons(errors: MutableList<ValidationError>) {
        fun check(icon: String?, path: String) {
            if (icon.isNullOrBlank()) return
            val validIdentifier = icon.matches(Regex("[A-Za-z][A-Za-z0-9_]*"))
            when {
                !validIdentifier -> errors.add(
                    ValidationError(
                        message = "Icon name '$icon' is not a valid identifier",
                        path = path,
                        suggestion = "Use letters/digits/underscore, e.g. one of: " +
                            com.magec.dsl.model.IconCatalog.names().joinToString(", ") + ".",
                    )
                )
                icon.contains("_") && icon.lowercase() !in com.magec.dsl.model.IconCatalog.map -> errors.add(
                    ValidationError(
                        message = "Unknown icon '$icon'",
                        path = path,
                        suggestion = "Snake_case names must come from the catalog: " +
                            com.magec.dsl.model.IconCatalog.names().joinToString(", ") +
                            ". Any PascalCase Material icon is accepted as-is.",
                    )
                )
            }
        }
        for ((screenName, screen) in spec.screens) {
            screen.actions.forEachIndexed { index, action ->
                check(action.icon, "app.yaml:screens.$screenName.actions[$index].icon")
            }
            screen.empty?.icon?.let { check(it, "app.yaml:screens.$screenName.empty.icon") }
        }
        spec.navigation?.tabs.orEmpty().forEachIndexed { index, tab ->
            check(tab.icon, "app.yaml:navigation.tabs[$index].icon")
        }
    }

    // --- Navigation: actions, tabs and types (DSL-3) ---

    /**
     * Validates navigation destinations that previously slipped through:
     * `navigate` without route or with a nonexistent route (`onNavigate("")` at
     * runtime), tabs without a valid route, top-level `set` without field or on a
     * nonexistent/computed field (silent no-op) and navigation types
     * without tabs when they need them (bottomTabs/drawer/rail).
     */
    private fun validateNavigationActions(errors: MutableList<ValidationError>) {
        val routeNames = spec.screens.keys + (spec.navigation?.routes?.keys ?: emptySet())
        val knownRoutes = routeNames + miniAppRoutes

        fun checkActions(
            actions: List<com.magec.dsl.model.Action>?,
            basePath: String,
            entity: com.magec.dsl.model.Entity?,
        ) {
            actions.orEmpty().forEachIndexed { index, action ->
                val path = "$basePath[$index]"
                when (action.type) {
                    com.magec.dsl.model.ActionType.NAVIGATE -> {
                        val route = action.route?.trim().orEmpty()
                        if (route.isEmpty()) {
                            errors.add(
                                ValidationError(
                                    message = "'navigate' requires 'route'",
                                    path = path,
                                    suggestion = "Destinos: ${routeNames.joinToString(", ")}.",
                                )
                            )
                        } else if (route !in knownRoutes) {
                            errors.add(
                                ValidationError(
                                    message = "'navigate' targets route '$route' which is not a screen or navigation route",
                                    path = path,
                                    suggestion = "Known: ${knownRoutes.joinToString(", ")}.",
                                )
                            )
                        }
                    }
                    com.magec.dsl.model.ActionType.SET -> {
                        val field = action.field?.trim().orEmpty()
                        if (field.isEmpty()) {
                            errors.add(
                                ValidationError(
                                    message = "'set' requires 'field'",
                                    path = path,
                                    suggestion = "Example: {type: set, field: estado, value: \"ok\"}",
                                )
                            )
                        } else if (entity == null || entity.fields[field] == null) {
                            errors.add(
                                ValidationError(
                                    message = "'set' targets unknown field '$field'",
                                    path = path,
                                    suggestion = if (entity == null) {
                                        "The screen has no entity; 'set' cannot store values here."
                                    } else {
                                        "Fields: ${entity.fields.keys.joinToString(", ")}."
                                    },
                                )
                            )
                        } else if (entity.fields[field]?.computed != null) {
                            errors.add(
                                ValidationError(
                                    message = "'set' cannot write computed field '$field'",
                                    path = path,
                                    suggestion = "Computed fields are read-only getters.",
                                )
                            )
                        }
                    }
                    else -> Unit
                }
                checkActions(action.onSuccess, "$path.onSuccess", entity)
                checkActions(action.onError, "$path.onError", entity)
            }
        }

        for ((screenName, screen) in spec.screens) {
            val entity = screen.entity?.let { spec.entities[it] }
            checkActions(screen.actions, "app.yaml:screens.$screenName.actions", entity)
            checkActions(screen.onSave, "app.yaml:screens.$screenName.onSave", entity)
            checkActions(screen.onDelete, "app.yaml:screens.$screenName.onDelete", entity)
        }

        val nav = spec.navigation ?: return
        if ((nav.type == com.magec.dsl.model.NavigationType.BOTTOM_TABS ||
                nav.type == com.magec.dsl.model.NavigationType.DRAWER ||
                nav.type == com.magec.dsl.model.NavigationType.RAIL) && nav.tabs.isEmpty()
        ) {
            errors.add(
                ValidationError(
                    message = "Navigation type '${nav.type.name.lowercase()}' requires 'tabs'",
                    path = "app.yaml:navigation.tabs",
                    suggestion = "Add at least one destination with {label, icon, route}.",
                )
            )
        }
        nav.tabs.forEachIndexed { index, tab ->
            if (tab.route !in knownRoutes) {
                errors.add(
                    ValidationError(
                        message = "Tab '$index' targets route '${tab.route}' which is not a screen or navigation route",
                        path = "app.yaml:navigation.tabs[$index].route",
                        suggestion = "Known: ${knownRoutes.joinToString(", ")}.",
                    )
                )
            }
        }
    }

    // ─── Settings (DSL-8) ───────────────────────────────────────────────

    /**
     * Settings: ENUM without `values` (empty dropdown), inert `min`/`max`,
     * type-unparseable `default`, sections with
     * nonexistent settings and settings that appear in no section (they stay
     * invisible on the screen).
     */
    private fun validateSettings(errors: MutableList<ValidationError>) {
        for ((name, setting) in spec.settings) {
            val path = "app.yaml:settings.$name"
            if (setting.type == com.magec.dsl.model.SettingType.ENUM && setting.values.isNullOrEmpty()) {
                errors.add(
                    ValidationError(
                        message = "Enum setting '$name' requires a 'values' array",
                        path = path,
                        suggestion = "Add 'values: [A, B, …]'.",
                    )
                )
            }
            if (setting.min != null || setting.max != null) {
                // T10: the settings screen validates the range WHEN typing
                // (it does not persist out of range and announces the error). It only makes
                // sense on numeric settings.
                val numericTypes = setOf(
                    com.magec.dsl.model.SettingType.INT,
                    com.magec.dsl.model.SettingType.DECIMAL,
                    com.magec.dsl.model.SettingType.CURRENCY,
                )
                if (setting.type !in numericTypes) {
                    errors.add(
                        ValidationError(
                            message = "Setting '$name' declares min/max but is '${setting.type.name.lowercase()}' (not numeric)",
                            path = path,
                            suggestion = "Remove min/max, or change the setting type to int/decimal/currency.",
                        )
                    )
                }
                for ((boundKey, boundValue) in listOf("min" to setting.min, "max" to setting.max)) {
                    if (boundValue != null && boundValue.toDoubleOrNull() == null) {
                        errors.add(
                            ValidationError(
                                message = "Setting '$name' $boundKey '$boundValue' is not a number",
                                path = "$path.$boundKey",
                                suggestion = "Use a numeric literal matching the setting type.",
                            )
                        )
                    }
                }
                val lo = setting.min?.toDoubleOrNull()
                val hi = setting.max?.toDoubleOrNull()
                if (lo != null && hi != null && lo > hi) {
                    errors.add(
                        ValidationError(
                            message = "Setting '$name' declares min ($lo) greater than max ($hi)",
                            path = path,
                            suggestion = "Invert the bounds.",
                        )
                    )
                }
            }
            setting.default?.let { default ->
                val valid = when (setting.type) {
                    com.magec.dsl.model.SettingType.BOOLEAN -> default.toBooleanStrictOrNull() != null
                    com.magec.dsl.model.SettingType.INT -> default.toIntOrNull() != null
                    com.magec.dsl.model.SettingType.DECIMAL -> default.toDoubleOrNull() != null
                    com.magec.dsl.model.SettingType.CURRENCY -> default.toLongOrNull() != null
                    else -> true
                }
                if (!valid) {
                    errors.add(
                        ValidationError(
                            message = "Default '$default' is not valid for a ${setting.type.name.lowercase()} setting",
                            path = "$path.default",
                        )
                    )
                }
            }
        }
        for ((screenName, screen) in spec.screens) {
            if (screen.type != com.magec.dsl.model.ScreenType.SETTINGS) continue
            val path = "app.yaml:screens.$screenName.sections"
            screen.sections.forEachIndexed { index, section ->
                section.fields.forEachIndexed { fieldIndex, field ->
                    if (field !in spec.settings) {
                        errors.add(
                            ValidationError(
                                message = "Section '${section.title}' lists '$field' which is not a setting",
                                path = "$path[$index].fields[$fieldIndex]",
                                suggestion = "Settings: ${spec.settings.keys.joinToString(", ")}.",
                            )
                        )
                    }
                }
            }
            if (screen.sections.isNotEmpty()) {
                val listed = screen.sections.flatMap { it.fields }.toSet()
                val missing = spec.settings.keys - listed
                if (missing.isNotEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Settings not listed in any section would be invisible: ${missing.joinToString(", ")}",
                            path = path,
                            suggestion = "Add them to a section or remove them.",
                        )
                    )
                }
            }
        }
    }


    /**
     * `data.auth: bearer` relied on the authModule that is no longer generated (the
     * login/register screens are rejected): without a real login flow the
     * token never arrives. apiKey does work (key via `secret.NAME`).
     */
    private fun validateDataConfig(errors: MutableList<ValidationError>) {
        val data = spec.data ?: return
        if (data.auth == com.magec.dsl.model.AuthType.BEARER) {
            errors.add(
                ValidationError(
                    message = "data.auth 'bearer' requires a real login flow, which is not implemented yet",
                    path = "app.yaml:data.auth",
                    suggestion = "Usa apiKey (con 'apiKey: secret.NAME') o auth: none hasta que exista login real.",
                )
            )
        }
        // T22 (reinforcement): with auth: apiKey the codegen only injects the
        // interceptor when apiKeyName AND apiKey exist; without them the config was
        // silently harmless. Now it is required.
        if (data.auth == com.magec.dsl.model.AuthType.API_KEY) {
            if (data.apiKeyName.isNullOrBlank()) {
                errors.add(
                    ValidationError(
                        message = "data.auth 'apiKey' requires data.apiKeyName (the header/query name)",
                        path = "app.yaml:data.apiKeyName",
                        suggestion = "Ej.: {auth: apiKey, apiKeyName: X-Api-Key, apiKey: secret.NOMBRE, apiKeyIn: header}.",
                    )
                )
            }
            if (data.apiKey.isNullOrBlank()) {
                errors.add(
                    ValidationError(
                        message = "data.auth 'apiKey' requires data.apiKey (literal o secret.NOMBRE declarado en secrets:)",
                        path = "app.yaml:data.apiKey",
                        suggestion = "Usa 'apiKey: secret.NOMBRE' y declara el secreto; el valor va en .env.local, nunca en app.yaml.",
                    )
                )
            }
        }
    }

    private fun validateEventSubscriptions(errors: MutableList<ValidationError>) {
        for ((screenName, screen) in spec.screens) {
            if (screen.events.isEmpty()) continue
            val basePath = "app.yaml:screens.$screenName"
            val entity = screen.entity?.let { spec.entities[it] }
            val declared = spec.plugins.map { it.id }.toSet()

            if (screen.type !in eventCapableScreenTypes) {
                errors.add(
                    ValidationError(
                        message = "Event subscriptions are not supported on '${screen.type.name.lowercase()}' screens yet",
                        path = "$basePath.events",
                        suggestion = "Use them on detail, form or wizard screens.",
                    )
                )
                continue
            }

            screen.events.forEachIndexed { index, subscription ->
                val path = "$basePath.events[$index]"
                val pluginId = subscription.plugin?.trim().orEmpty()
                val eventId = subscription.event?.trim().orEmpty()
                if (pluginId.isEmpty() || eventId.isEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Event subscription requires 'plugin' and 'event'",
                            path = path,
                            suggestion = "Example: {plugin: sensors, event: motion, throttleMs: \"2000\", onEvent: [...]}",
                        )
                    )
                    return@forEachIndexed
                }

                val entry = PluginCatalog.find(pluginId)
                when {
                    entry == null -> errors.add(
                        ValidationError(
                            message = "Event subscription references unknown plugin '$pluginId'",
                            path = path,
                            suggestion = "Known plugins: ${PluginCatalog.ids.joinToString(", ")}.",
                        )
                    )
                    pluginId !in declared -> errors.add(
                        ValidationError(
                            message = "Event subscription uses plugin '$pluginId' which is not declared in plugins:",
                            path = path,
                            suggestion = "Add '- id: $pluginId' to plugins: — plugins are compiled in only when declared.",
                        )
                    )
                    eventId !in entry.events -> errors.add(
                        ValidationError(
                            message = "Plugin '$pluginId' has no event '$eventId'",
                            path = path,
                            suggestion = if (entry.events.isEmpty()) {
                                "Plugin '$pluginId' exposes no streaming events yet."
                            } else {
                                "Available events of '$pluginId': ${entry.events.joinToString(", ")}."
                            },
                        )
                    )
                }

                val throttle = subscription.throttleMs?.trim()?.toLongOrNull()
                if (subscription.throttleMs != null && (throttle == null || throttle !in throttleRange)) {
                    errors.add(
                        ValidationError(
                            message = "Event subscription 'throttleMs' must be 0..60000 (milliseconds)",
                            path = path,
                            suggestion = "Example: throttleMs: \"2000\". Use \"0\" (or omit it) for every event.",
                        )
                    )
                } else if ("$pluginId.$eventId" in throttledEvents &&
                    (throttle == null || throttle < 100L)
                ) {
                    errors.add(
                        ValidationError(
                            message = "Event '$pluginId.$eventId' requires 'throttleMs' of at least 100",
                            path = path,
                            suggestion = "Sensor streams run at tens of Hz; without sampling the chain would run constantly. Example: throttleMs: \"2000\".",
                        )
                    )
                }

                if (subscription.onEvent.isEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Event subscription '$pluginId.$eventId' has an empty 'onEvent'",
                            path = path,
                            suggestion = "Add at least one chained action (set, showSnackbar, call…).",
                        )
                    )
                } else {
                    validateChain(
                        subscription.onEvent, "$path.onEvent", screen, entity, declared, errors,
                        depth = 1, allowResult = false, allowEvent = true,
                    )
                }
            }
        }
    }

    /**
     * `type: plugin` screens (F7): the plugin must be declared in
     * `plugins:` and the screen must exist in its catalog. Without this, the
     * codegen would emit a route that shows an error at runtime.
     */
    private fun validatePluginScreens(errors: MutableList<ValidationError>) {
        val declared = spec.plugins.map { it.id }.toSet()
        for ((name, screen) in spec.screens) {
            val path = "app.yaml:screens.$name"
            if (screen.type != com.magec.dsl.model.ScreenType.PLUGIN) {
                if (screen.plugin != null || screen.screen != null) {
                    errors.add(
                        ValidationError(
                            message = "Screen '$name' sets 'plugin'/'screen' but its type is not 'plugin'",
                            path = path,
                            suggestion = "Use type: plugin or remove those fields.",
                        )
                    )
                }
                continue
            }

            val pluginId = screen.plugin
            val screenId = screen.screen
            if (pluginId.isNullOrBlank() || screenId.isNullOrBlank()) {
                errors.add(
                    ValidationError(
                        message = "Plugin screen '$name' requires 'plugin' and 'screen'",
                        path = path,
                        suggestion = "Example: type: plugin, plugin: sensors, screen: live",
                    )
                )
                continue
            }

            val entry = PluginCatalog.find(pluginId)
            when {
                entry == null -> errors.add(
                    ValidationError(
                        message = "Plugin screen '$name' references unknown plugin '$pluginId'",
                        path = path,
                        suggestion = "Known plugins: ${PluginCatalog.ids.joinToString(", ")}.",
                    )
                )
                entry.kind != PluginCatalog.Kind.CODE_PLUGIN -> errors.add(
                    ValidationError(
                        message = "Plugin '$pluginId' does not provide screens",
                        path = path,
                        suggestion = "Available plugin ids with screens: " +
                            PluginCatalog.entries.filter { it.screens.isNotEmpty() }.joinToString(", ") { it.id } + ".",
                    )
                )
                pluginId !in declared -> errors.add(
                    ValidationError(
                        message = "Plugin screen '$name' uses plugin '$pluginId' which is not declared in plugins:",
                        path = path,
                        suggestion = "Add '- id: $pluginId' to plugins: — plugins are compiled in only when declared.",
                    )
                )
                screenId !in entry.screens -> errors.add(
                    ValidationError(
                        message = "Plugin '$pluginId' has no screen '$screenId'",
                        path = path,
                        suggestion = "Available screens of '$pluginId': ${entry.screens.joinToString(", ")}.",
                    )
                )
            }
        }

        // Routes with params are for detail/form; a plugin screen
        // receives its parameters via its own screen's `params:`.
        for ((routeName, route) in spec.navigation?.routes.orEmpty()) {
            if (route.params.isEmpty()) continue
            val target = spec.screens[route.screen] ?: continue
            if (target.type == com.magec.dsl.model.ScreenType.PLUGIN) {
                errors.add(
                    ValidationError(
                        message = "Route '$routeName' declares params for plugin screen '${route.screen}'",
                        path = "app.yaml:navigation.routes.$routeName.params",
                        suggestion = "Declare params on the screen itself (screens.${route.screen}.params).",
                    )
                )
            }
        }
    }

    /**
     * Only plugins from the platform catalog can be declared: each
     * catalog entry guarantees the sources/AARs the
     * codegen will reference exist. An unknown id would produce an app that
     * does not compile - it is blocked here with the list of valid ids.
     */
    private fun validatePlugins(errors: MutableList<ValidationError>) {
        val seen = HashSet<String>()
        for (plugin in spec.plugins) {
            val path = "app.yaml:plugins.${plugin.id}"
            // The plugin version travels with the platform: declaring another
            // promised version control that does not exist.
            if (plugin.version != PluginCatalog.PLUGIN_VERSION) {
                errors.add(
                    ValidationError(
                        message = "Plugin '${plugin.id}' declares version '${plugin.version}' but factory plugins ship at ${PluginCatalog.PLUGIN_VERSION}",
                        path = "$path.version",
                        suggestion = "Usa version: \"${PluginCatalog.PLUGIN_VERSION}\".",
                    )
                )
            }
            if (!seen.add(plugin.id)) {
                errors.add(
                    ValidationError(
                        message = "Plugin '${plugin.id}' is declared more than once",
                        path = path,
                        suggestion = "Remove the duplicate entry.",
                    )
                )
            }
            val entry = PluginCatalog.find(plugin.id)
            if (entry == null) {
                val unavailableReason = PluginCatalog.unavailable[plugin.id]
                errors.add(
                    ValidationError(
                        message = if (unavailableReason != null) {
                            "Plugin '${plugin.id}' is not available yet: $unavailableReason"
                        } else {
                            "Unknown plugin '${plugin.id}'"
                        },
                        path = path,
                        suggestion = if (unavailableReason != null) {
                            "Remove it from plugins:; it will be added back when a real implementation lands (roadmap P1.11)."
                        } else {
                            "Known plugins: ${PluginCatalog.ids.joinToString(", ")}. " +
                                "Plugins are compiled into the app only when declared here."
                        },
                    )
                )
            } else {
                // Config without which the plugin cannot work: build error,
                // not false success at runtime.
                for (key in entry.requiredConfig) {
                    if (plugin.config[key].isNullOrBlank()) {
                        errors.add(
                            ValidationError(
                                message = "Plugin '${plugin.id}' requires config.$key",
                                path = "$path.config.$key",
                                suggestion = "Add '$key' under plugins > ${plugin.id} > config: in app.yaml.",
                            )
                        )
                    }
                }
                // `i18n.languages` travels into `magec_locale_config.xml`: a malformed
                // tag would break the generated project's build (or
                // inject resources), so it is validated here (P1).
                if (plugin.id == "i18n") {
                    val tag = Regex("^[a-zA-Z]{2,3}(-[A-Za-z0-9]{2,8})*$")
                    plugin.config["languages"].orEmpty()
                        .split(',')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { locale ->
                            if (!tag.matches(locale)) {
                                errors.add(
                                    ValidationError(
                                        message = "i18n config.languages contains '$locale', which is not a BCP-47 language tag",
                                        path = "$path.config.languages",
                                        suggestion = "Use tags like es, en-US, pt-BR, zh-Hans.",
                                    )
                                )
                            }
                        }
                }
            }
            if (plugin.source != PluginSource.AUTO && plugin.source != PluginSource.LOCAL) {
                errors.add(
                    ValidationError(
                        message = "Plugin source '${plugin.source.name.lowercase()}' is not supported yet for '${plugin.id}'",
                        path = "$path.source",
                        suggestion = "Use source: local (default) — the plugin ships with the Magec platform.",
                    )
                )
            }
        }
    }

    /**
     * Entity/field/screen/setting names become Kotlin classes, properties,
     * functions and DataStore-backed state. Names that cannot survive that
     * translation (`class`, `object`, `my-field`, `2do`) must fail here
     * with an actionable message instead of producing uncompilable Kotlin.
     */
    private fun validateIdentifiers(errors: MutableList<ValidationError>) {
        val identifierRegex = Regex("^[A-Za-z][A-Za-z0-9_]*$")

        fun check(kind: String, path: String, name: String) {
            if (!identifierRegex.matches(name)) {
                errors.add(
                    ValidationError(
                        message = "$kind '$name' is not a valid identifier",
                        path = path,
                        suggestion = "Use letters and digits only, starting with a letter " +
                            "(underscores allowed); it becomes Kotlin source code.",
                    )
                )
            } else if (name in KOTLIN_KEYWORDS) {
                errors.add(
                    ValidationError(
                        message = "$kind '$name' collides with a Kotlin keyword",
                        path = path,
                        suggestion = "Rename it (e.g. '${name}Item' or '${name}_value').",
                    )
                )
            }
        }

        for ((name, entity) in spec.entities) {
            check("Entity", "app.yaml:entities.$name", name)
            // Distinct field names can collapse to the same snake_case
            // resource/table key ('myField' vs 'my_field') and break AAPT.
            val bySnake = HashMap<String, String>()
            for (fieldName in entity.fields.keys) {
                check("Field", "app.yaml:entities.$name.fields.$fieldName", fieldName)
                val key = resourceKey(fieldName)
                val prev = bySnake[key]
                if (prev != null) {
                    errors.add(
                        ValidationError(
                            message = "Fields '$prev' and '$fieldName' collide on resource key '$key'",
                            path = "app.yaml:entities.$name.fields.$fieldName",
                            suggestion = "Rename one of them so generated strings/tables stay unique.",
                        )
                    )
                } else {
                    bySnake[key] = fieldName
                }
            }
        }
        for ((name, screen) in spec.screens) {
            check("Screen", "app.yaml:screens.$name", name)
        }
        for (settingName in spec.settings.keys) {
            check("Setting", "app.yaml:settings.$settingName", settingName)
        }
    }

    /**
     * Fields referenced by a summary's `where` condition (the same
     * false positives computed no longer has: literals, keywords and
     * date properties are excluded in [extractFieldRefs]).
     */
    private fun validateSummaryCondition(
        condition: String?,
        summaryKey: String,
        path: String,
        entity: com.magec.dsl.model.Entity,
        entityName: String?,
        errors: MutableList<ValidationError>,
    ) {
        if (condition == null) return
        for (ref in extractFieldRefs(condition)) {
            if (entity.fields[ref] == null) {
                errors.add(
                    ValidationError(
                        message = "Summary '$summaryKey' condition references '$ref' which is not a field of '$entityName'",
                        path = path,
                        suggestion = "Fields: ${entity.fields.keys.joinToString(", ")}.",
                    )
                )
            }
        }
    }

    // ─── Config de list y widgets de dashboard (DSL-5/6/7) ───────────────

    /**
     * `list` fields (sort/search/filter/items/summary) and dashboard widgets that
     * the codegen references directly: a typo generated
     * `it.typo` (does not compile) or a summary that never updated.
     */
    private fun validateListAndDashboard(errors: MutableList<ValidationError>) {
        for ((name, screen) in spec.screens) {
            val entity = screen.entity?.let { spec.entities[it] }
            if (screen.type == com.magec.dsl.model.ScreenType.LIST && entity != null) {
                val path = "app.yaml:screens.$name"

                screen.sort?.let { sort ->
                    val parts = sort.trim().split(Regex("\\s+"))
                    val field = parts.firstOrNull().orEmpty()
                    val dir = parts.getOrNull(1)?.lowercase()
                    if (field.isEmpty() || (entity.fields[field] == null && field !in AUTO_FIELDS)) {
                        errors.add(
                            ValidationError(
                                message = "Sort field '$field' is not a field of '${screen.entity}'",
                                path = "$path.sort",
                                suggestion = "Fields: ${entity.fields.keys.joinToString(", ")}, " +
                                    "${AUTO_FIELDS.joinToString(", ")} (automatic).",
                            )
                        )
                    }
                    if (dir != null && dir != "asc" && dir != "desc") {
                        errors.add(
                            ValidationError(
                                message = "Sort direction '$dir' must be 'asc' or 'desc'",
                                path = "$path.sort",
                            )
                        )
                    }
                }

                screen.search.forEachIndexed { index, field ->
                    val f = entity.fields[field]
                    if (f == null) {
                        errors.add(
                            ValidationError(
                                message = "Search field '$field' is not a field of '${screen.entity}'",
                                path = "$path.search[$index]",
                                suggestion = "Fields: ${entity.fields.keys.joinToString(", ")}.",
                            )
                        )
                    } else if (f.type != FieldType.TEXT && f.type != FieldType.LONG_TEXT &&
                        f.type != FieldType.EMAIL && f.type != FieldType.PHONE &&
                        f.type != FieldType.URL && f.type != FieldType.ENUM
                    ) {
                        errors.add(
                            ValidationError(
                                message = "Search field '$field' is ${f.type.name.lowercase()}: only text-like fields can be searched",
                                path = "$path.search[$index]",
                                suggestion = "Usa text/longText/email/phone/url/enum, o quítalo de search.",
                            )
                        )
                    }
                }

                screen.filter.forEachIndexed { index, filter ->
                    val f = entity.fields[filter.field ?: ""]
                    when {
                        filter.field == null || f == null -> errors.add(
                            ValidationError(
                                message = "Filter field '${filter.field}' is not a field of '${screen.entity}'",
                                path = "$path.filter[$index].field",
                                suggestion = "Fields: ${entity.fields.keys.joinToString(", ")}.",
                            )
                        )
                        // T9: chips/select en enums, toggle en booleanos y
                        // dateRange on dates; all with real UI and VM.
                        filter.type == com.magec.dsl.model.FilterType.TOGGLE -> {
                            if (f.type != FieldType.BOOLEAN) errors.add(
                                ValidationError(
                                    message = "Filter 'toggle' on '${filter.field}' needs a boolean field (it is ${f.type.name.lowercase()})",
                                    path = "$path.filter[$index]",
                                    suggestion = "Usa type: toggle solo sobre campos boolean, o chips/select sobre enums.",
                                )
                            )
                        }
                        filter.type == com.magec.dsl.model.FilterType.DATE_RANGE -> {
                            if (f.type != FieldType.DATE) errors.add(
                                ValidationError(
                                    message = "Filter 'dateRange' on '${filter.field}' needs a date field (it is ${f.type.name.lowercase()})",
                                    path = "$path.filter[$index]",
                                    suggestion = "Usa type: dateRange solo sobre campos date (datetime próximamente).",
                                )
                            )
                        }
                        f.type != FieldType.ENUM || f.values.isNullOrEmpty() -> errors.add(
                            ValidationError(
                                message = "Filter field '${filter.field}' is ${f.type.name.lowercase()}: chips/select necesitan enum con values (toggle → boolean, dateRange → date)",
                                path = "$path.filter[$index].field",
                                suggestion = "Declara el campo como enum con values, o usa el filter type adecuado.",
                            )
                        )
                    }
                }

                screen.items?.let { items ->
                    listOf(
                        "title" to items.title,
                        "subtitle" to items.subtitle,
                        "trailing" to items.trailing,
                        "image" to items.image,
                    ).forEach { (role, field) ->
                        if (field != null && entity.fields[field] == null) {
                            errors.add(
                                ValidationError(
                                    message = "items.$role field '$field' is not a field of '${screen.entity}'",
                                    path = "$path.items.$role",
                                    suggestion = "Fields: ${entity.fields.keys.joinToString(", ")}.",
                                )
                            )
                        }
                    }
                }

                // summary: collision with the list UiState and expressions
                // supported by the codegen (count/sum/avg with a real field).
                for ((summaryKey, summaryConfig) in screen.summary) {
                    if (summaryKey in LIST_UISTATE_RESERVED) {
                        errors.add(
                            ValidationError(
                                message = "Summary '$summaryKey' collides with a built-in list state property",
                                path = "$path.summary.$summaryKey",
                                suggestion = "Reserved names: ${LIST_UISTATE_RESERVED.joinToString(", ")} (usa 'count' para el contador).",
                            )
                        )
                    }
                    val expression = summaryConfig.expression.trim()
                    val numericField = Regex("^(sum|avg)\\(\\s*[A-Za-z0-9_]+\\s*(?:where\\s+(.+?))?\\s*,\\s*([A-Za-z0-9_]+)\\s*\\)$")
                        .find(expression)
                    val countForm = Regex("^count\\(\\s*(?:[A-Za-z0-9_]+\\s*)?(?:where\\s+(.+?))?\\s*\\)$")
                        .find(expression)
                    when {
                        countForm != null -> {
                            val condition = countForm.groupValues[1].takeIf { it.isNotBlank() }
                            validateSummaryCondition(condition, summaryKey, "$path.summary.$summaryKey.expression", entity, screen.entity, errors)
                        }
                        numericField != null -> {
                            val condition = numericField.groupValues[2].takeIf { it.isNotBlank() }
                            validateSummaryCondition(condition, summaryKey, "$path.summary.$summaryKey.expression", entity, screen.entity, errors)
                            val field = numericField.groupValues[3]
                            val target = entity.fields[field]
                            if (target == null) {
                                errors.add(
                                    ValidationError(
                                        message = "Summary '$summaryKey' references field '$field' which is not a field of '${screen.entity}'",
                                        path = "$path.summary.$summaryKey.expression",
                                        suggestion = "Fields: ${entity.fields.keys.joinToString(", ")}.",
                                    )
                                )
                            } else if (target.type != FieldType.INT &&
                                target.type != FieldType.DECIMAL &&
                                target.type != FieldType.CURRENCY
                            ) {
                                errors.add(
                                    ValidationError(
                                        message = "Summary '$summaryKey' needs a numeric field, but '$field' is ${target.type.name.lowercase()}",
                                        path = "$path.summary.$summaryKey.expression",
                                    )
                                )
                            }
                        }
                        else -> errors.add(
                            ValidationError(
                                message = "Summary expression '$expression' is not supported",
                                path = "$path.summary.$summaryKey.expression",
                                suggestion = "Supported: count(<entity>), count(<entity> where <condition>), " +
                                    "sum(<entity>[, where <condition>], <numericField>), avg(…).",
                            )
                        )
                    }
                }
            }

            if (screen.type == com.magec.dsl.model.ScreenType.DASHBOARD) {
                val path = "app.yaml:screens.$name"
                val labels = mutableSetOf<String>()
                screen.widgets.forEachIndexed { index, widget ->
                    val widgetEntity: Pair<String, com.magec.dsl.model.Entity>? =
                        widget.entity?.let { entityName ->
                            spec.entities[entityName]?.let { entityName to it }
                        } ?: spec.entities.entries.firstOrNull()?.let { it.key to it.value }
                    if (widget.entity != null && widget.entity !in spec.entities) {
                        errors.add(
                            ValidationError(
                                message = "Widget entity '${widget.entity}' is not defined",
                                path = "$path.widgets[$index].entity",
                                suggestion = "Entities: ${spec.entities.keys.joinToString(", ")}.",
                            )
                        )
                    }
                    widget.groupBy?.let { field ->
                        if (widgetEntity?.second?.fields?.get(field) == null) {
                            errors.add(
                                ValidationError(
                                    message = "Widget groupBy '$field' is not a field of '${widgetEntity?.first}'",
                                    path = "$path.widgets[$index].groupBy",
                                    suggestion = "Fields: ${widgetEntity?.second?.fields?.keys?.joinToString(", ")}.",
                                )
                            )
                        }
                    }
                    widget.value?.let { field ->
                        if (widgetEntity?.second?.fields?.get(field) == null) {
                            errors.add(
                                ValidationError(
                                    message = "Widget value '$field' is not a field of '${widgetEntity?.first}'",
                                    path = "$path.widgets[$index].value",
                                    suggestion = "Fields: ${widgetEntity?.second?.fields?.keys?.joinToString(", ")}.",
                                )
                            )
                        }
                    }
                    // `sort` only takes effect on list widgets (the codegen
                    // applies it before the `take(limit)`); on other types it would be
                    // a silent no-op.
                    widget.sort?.let { raw ->
                        if (widget.type != com.magec.dsl.model.WidgetType.LIST) {
                            errors.add(
                                ValidationError(
                                    message = "Widget sort is only supported on 'list' widgets",
                                    path = "$path.widgets[$index].sort",
                                    suggestion = "Remove it, or change the widget type to 'list'.",
                                )
                            )
                        }
                        val field = raw.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                        if (field.isEmpty() || (widgetEntity?.second?.fields?.get(field) == null && field !in AUTO_FIELDS)) {
                            errors.add(
                                ValidationError(
                                    message = "Widget sort field '$field' is not a field of '${widgetEntity?.first}'",
                                    path = "$path.widgets[$index].sort",
                                    suggestion = "Use 'field' or 'field asc|desc'. Fields: " +
                                        "${widgetEntity?.second?.fields?.keys?.joinToString(", ")}, " +
                                        "${AUTO_FIELDS.joinToString(", ")} (automatic).",
                                )
                            )
                        }
                    }
                    val label = widget.label?.trim().orEmpty()
                    if (label.isNotEmpty() && !labels.add(label)) {
                        errors.add(
                            ValidationError(
                                message = "Duplicate widget label '$label' would collide in the screen state",
                                path = "$path.widgets[$index].label",
                                suggestion = "Use a unique label per widget.",
                            )
                        )
                    }
                    if (widget.type == com.magec.dsl.model.WidgetType.CHART &&
                        widget.value != null
                    ) {
                        // A chart `value:` drives a sumOf over the group; a
                        // non-numeric target would silently chart zeros.
                        // Omitting `value:` is valid and means record count
                        // per group (see the chart codegen).
                        val target = widget.value?.trim()?.let { widgetEntity?.second?.fields?.get(it) }
                        if (target != null &&
                            target.type != com.magec.dsl.model.FieldType.INT &&
                            target.type != com.magec.dsl.model.FieldType.DECIMAL &&
                            target.type != com.magec.dsl.model.FieldType.CURRENCY
                        ) {
                            errors.add(
                                ValidationError(
                                    message = "Chart widget value '${widget.value?.trim()}' must be numeric (int/decimal/currency), not ${target.type.name.lowercase()}",
                                    path = "$path.widgets[$index].value",
                                    suggestion = "Pick a numeric field, or omit 'value' to chart the record count per group.",
                                )
                            )
                        }
                    }
                    if (widget.type == com.magec.dsl.model.WidgetType.STAT) {
                        val expression = widget.expression
                        if (expression != null &&
                            !expression.contains("count(") &&
                            !expression.contains("sum(") &&
                            !expression.contains("avg(")
                        ) {
                            errors.add(
                                ValidationError(
                                    message = "Widget expression '$expression' is not supported",
                                    path = "$path.widgets[$index].expression",
                                    suggestion = "Supported: count(...), sum(..., field), avg(..., field).",
                                )
                            )
                        }
                        if ((expression?.contains("sum(") == true || expression?.contains("avg(") == true) &&
                            widget.value == null
                        ) {
                            errors.add(
                                ValidationError(
                                    message = "Widget with sum/avg requires 'value' (the numeric field to aggregate)",
                                    path = "$path.widgets[$index].value",
                                    suggestion = "Add 'value: <numericField>'.",
                                )
                            )
                        }
                        // For sum/avg, `value` must be numeric: the codegen
                        // runs sumOf/average over it, so a text field would
                        // compile only to aggregate nothing.
                        val valueField = widget.value?.trim()
                        if (valueField != null &&
                            (expression?.contains("sum(") == true || expression?.contains("avg(") == true)
                        ) {
                            val target = widgetEntity?.second?.fields?.get(valueField)
                            if (target != null &&
                                target.type != com.magec.dsl.model.FieldType.INT &&
                                target.type != com.magec.dsl.model.FieldType.DECIMAL &&
                                target.type != com.magec.dsl.model.FieldType.CURRENCY
                            ) {
                                errors.add(
                                    ValidationError(
                                        message = "Widget $index value '$valueField' must be numeric (int/decimal/currency), not ${target.type.name.lowercase()}",
                                        path = "$path.widgets[$index].value",
                                        suggestion = "Pick a numeric field for sum/avg.",
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Mirrors CodegenUtils.snakeCase (codegen-core); kept local because the
    // parser module must not depend on codegen modules.
    private fun resourceKey(text: String): String = text
        .replace(Regex("([a-z])([A-Z])"), "$1_$2")
        .replace(Regex("[\\s\\-]+"), "_")
        .replace(Regex("[^a-zA-Z0-9_]"), "")
        .lowercase()

    private fun validateAppId(errors: MutableList<ValidationError>) {
        val appId = spec.app.id
        val regex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
        if (!regex.matches(appId)) {
            errors.add(
                ValidationError(
                    message = "app.id '$appId' does not match pattern [a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+",
                    path = "app.yaml:app.id",
                    suggestion = "Must be a valid reverse-domain identifier with at least 2 segments (e.g. com.magec.apps.miapp)",
                )
            )
        }
    }

    private fun validateEntities(errors: MutableList<ValidationError>) {
        for ((name, entity) in spec.entities) {
            for ((fieldName, field) in entity.fields) {
                if (field.widget != null && field.widget != "slider") {
                    errors.add(
                        ValidationError(
                            message = "Unknown widget '${field.widget}' on field '$fieldName'",
                            path = "app.yaml:entities.$name.fields.$fieldName",
                            suggestion = "Supported widgets: slider (numeric fields).",
                        )
                    )
                }
                if (field.widget == "slider" &&
                    field.type !in setOf(FieldType.INT, FieldType.DECIMAL, FieldType.CURRENCY)
                ) {
                    errors.add(
                        ValidationError(
                            message = "widget 'slider' requires a numeric field (int/decimal/currency); '$fieldName' is ${field.type.name.lowercase()}",
                            path = "app.yaml:entities.$name.fields.$fieldName",
                            suggestion = "Change the field type or remove the widget.",
                        )
                    )
                }
                if (field.type == FieldType.ENUM && field.values.isNullOrEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Enum field '$fieldName' in entity '$name' requires a 'values' array",
                            path = "app.yaml:entities.$name.fields.$fieldName",
                        )
                    )
                }
                if (field.type == FieldType.LOCATION || field.type == FieldType.RELATION_LIST) {
                    // The codegen has no useful literal for these types: the
                    // default was silently replaced by a neutral value
                    // (0,0 / emptyList). Explicit rejection, zero stubs.
                    if (field.default != null) {
                        errors.add(
                            ValidationError(
                                message = "Field '$fieldName' of type ${field.type.name.lowercase()} does not support 'default' (it was silently ignored)",
                                path = "app.yaml:entities.$name.fields.$fieldName",
                                suggestion = "Remove 'default'; location starts unanswered (null) until the user picks coordinates.",
                            )
                        )
                    }
                }
                if (field.type == FieldType.DATE || field.type == FieldType.DATETIME || field.type == FieldType.TIME) {
                    // An unparseable temporal default became now()
                    // without warning (the declared value died in the codegen).
                    field.default?.let { d ->
                        val ok = d.equals("now", ignoreCase = true) || runCatching {
                            when (field.type) {
                                FieldType.DATE -> java.time.LocalDate.parse(d)
                                FieldType.TIME -> java.time.LocalTime.parse(d)
                                else -> runCatching { java.time.Instant.parse(d) }.getOrNull()
                                    ?: java.time.LocalDate.parse(d).atStartOfDay(java.time.ZoneOffset.UTC).toInstant()
                            }
                        }.isSuccess
                        if (!ok) {
                            errors.add(
                                ValidationError(
                                    message = "Field '$fieldName' has a '${field.type.name.lowercase()}' default '$d' that is not 'now' nor an ISO literal",
                                    path = "app.yaml:entities.$name.fields.$fieldName",
                                    suggestion = "Use 'now' or ISO (2030-01-01, 08:30, 2030-01-01T08:00:00Z); an unparseable value used to be replaced by today's date.",
                                )
                            )
                        }
                    }
                }
                if (field.type == FieldType.RELATION || field.type == FieldType.RELATION_LIST) {
                    // Without relationTo the codegen generates a dropdown that never
                    // carga opciones (relationTo ?: continue): muerto.
                    if (field.relationTo == null) {
                        errors.add(
                            ValidationError(
                                message = "Field '$fieldName' of type ${field.type.name.lowercase()} requires 'relationTo'",
                                path = "app.yaml:entities.$name.fields.$fieldName",
                                suggestion = "Add 'relationTo: <Entity>'. Available: ${spec.entities.keys.joinToString(", ")}.",
                            )
                        )
                    } else if (field.relationTo !in spec.entities) {
                        errors.add(
                            ValidationError(
                                message = "Field '$fieldName' references entity '${field.relationTo}' which is not defined",
                                path = "app.yaml:entities.$name.fields.$fieldName",
                                suggestion = spec.entities.keys
                                    .minByOrNull { levenshtein(it, field.relationTo ?: "") }
                                    ?.let { "Did you mean '$it'?" },
                            )
                        )
                    }
                }
            }
        }
    }

    private fun validateScreens(errors: MutableList<ValidationError>) {
        for ((name, screen) in spec.screens) {
            val screenEntity = screen.entity
            if (screenEntity != null && screenEntity !in spec.entities) {
                val suggestion = spec.entities.keys
                    .minByOrNull { levenshtein(it, screenEntity) }
                    ?.let { "Did you mean '$it'?" }
                errors.add(
                    ValidationError(
                        message = "Screen '$name' references entity '$screenEntity' which is not defined",
                        path = "app.yaml:screens.$name",
                        suggestion = suggestion,
                    )
                )
            }
            // Zero-stubs policy: unimplemented surface types fail loudly.
            if (screen.type == com.magec.dsl.model.ScreenType.LOGIN ||
                screen.type == com.magec.dsl.model.ScreenType.REGISTER
            ) {
                errors.add(
                    ValidationError(
                        message = "'${screen.type.name.lowercase()}' screens are not implemented yet (they showed an infinite spinner and never authenticated)",
                        path = "app.yaml:screens.$name",
                        suggestion = "Usa el plugin de auth real cuando exista (roadmap) o una pantalla propia; rechazado por la política cero-stubs.",
                    )
                )
            }
            if (screen.type == com.magec.dsl.model.ScreenType.WIZARD &&
                (screen.entity == null || screen.steps.isEmpty() && screen.fields.isEmpty())
            ) {
                errors.add(
                    ValidationError(
                        message = "Wizard screen '$name' requires an entity and steps or fields",
                        path = "app.yaml:screens.$name",
                        suggestion = "Add entity + 'steps:' map (title -> field names).",
                    )
                )
            }
            // list/detail/form sin entity generaban `Entity`/`EntityRepository`
            // nonexistent (does not compile) - wizard already required it.
            if (screen.entity == null &&
                (screen.type == com.magec.dsl.model.ScreenType.LIST ||
                    screen.type == com.magec.dsl.model.ScreenType.DETAIL ||
                    screen.type == com.magec.dsl.model.ScreenType.FORM)
            ) {
                errors.add(
                    ValidationError(
                        message = "'${screen.type.name.lowercase()}' screen '$name' requires an 'entity'",
                        path = "app.yaml:screens.$name",
                        suggestion = "Add 'entity: <Name>'. Available: ${spec.entities.keys.joinToString(", ")}.",
                    )
                )
            }
            // Detail screens silently dropped unsupported action types at
            // codegen; reject them here so nothing vanishes without a trace.
            if (screen.type == com.magec.dsl.model.ScreenType.DETAIL) {
                for ((i, action) in (screen.actions ?: emptyList()).withIndex()) {
                    if (action.type !in DETAIL_SUPPORTED_ACTIONS) {
                        errors.add(
                            ValidationError(
                                message = "Detail screen '$name' does not support action '${action.type}'",
                                path = "app.yaml:screens.$name.actions[$i]",
                                suggestion = "Supported: ${DETAIL_SUPPORTED_ACTIONS.joinToString(", ") { actionName(it) }}.",
                            )
                        )
                    }
                }
            }
            // list only emits the FAB with the first navigate action: the rest
            // was silently discarded.
            if (screen.type == com.magec.dsl.model.ScreenType.LIST) {
                val navigates = screen.actions.count { it.type == com.magec.dsl.model.ActionType.NAVIGATE }
                for ((i, action) in screen.actions.withIndex()) {
                    if (action.type !in LIST_SUPPORTED_ACTIONS) {
                        errors.add(
                            ValidationError(
                                message = "List screen '$name' does not support action '${action.type?.let { actionName(it) }}'",
                                path = "app.yaml:screens.$name.actions[$i]",
                                suggestion = "Lists only emit the FAB: use a single navigate action, or put buttons on a detail screen.",
                            )
                        )
                    }
                }
                if (navigates > 1) {
                    errors.add(
                        ValidationError(
                            message = "List screen '$name' declares $navigates navigate actions but only the first becomes the FAB",
                            path = "app.yaml:screens.$name.actions",
                            suggestion = "Keep a single navigate (FAB) and move the rest to a detail screen.",
                        )
                    )
                }
            }
            // Form/wizard only emit call/requestPermission buttons (the rest
            // was silently discarded in the codegen).
            if (screen.type == com.magec.dsl.model.ScreenType.FORM ||
                screen.type == com.magec.dsl.model.ScreenType.WIZARD
            ) {
                for ((i, action) in (screen.actions ?: emptyList()).withIndex()) {
                    if (action.type !in FORM_SUPPORTED_ACTIONS) {
                        errors.add(
                            ValidationError(
                                message = "'${screen.type.name.lowercase()}' screen '$name' does not support action '${action.type}'",
                                path = "app.yaml:screens.$name.actions[$i]",
                                suggestion = "Supported on ${screen.type.name.lowercase()}: " +
                                    "${FORM_SUPPORTED_ACTIONS.joinToString(", ") { actionName(it) }}. " +
                                    "Usa un detail para navegación/set, o los botones automáticos de guardar/volver.",
                            )
                        )
                    }
                }
                // onSave/onDelete: only save/delete/back (the codegen runs
                // save and delete itself; the rest would have no effect).
                for ((listName, list) in listOf("onSave" to screen.onSave, "onDelete" to screen.onDelete)) {
                    list.orEmpty().forEachIndexed { index, action ->
                        if (action.type != null && action.type !in FORM_SAVE_ACTIONS) {
                            errors.add(
                                ValidationError(
                                    message = "'$listName' does not support action '${action.type}'",
                                    path = "app.yaml:screens.$name.$listName[$index]",
                                    suggestion = "Supported: ${FORM_SAVE_ACTIONS.joinToString(", ") { actionName(it) }}.",
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun validateNavigation(errors: MutableList<ValidationError>) {
        val nav = spec.navigation ?: return
        if (nav.start !in spec.screens) {
            errors.add(
                ValidationError(
                    message = "Navigation start '$nav.start' is not a defined screen",
                    path = "app.yaml:navigation.start",
                    suggestion = spec.screens.keys.takeIf { it.isNotEmpty() }
                        ?.let { "Available screens: ${it.joinToString(", ")}" },
                )
            )
        }
        for ((routeName, route) in nav.routes) {
            if (route.screen !in spec.screens) {
                errors.add(
                    ValidationError(
                        message = "Route '$routeName' references screen '${route.screen}' which is not defined",
                        path = "app.yaml:navigation.routes.$routeName",
                    )
                )
            } else if (route.params.size > 1) {
                // The NavGraph uses the first parameter as the record id
                // (loadItem/loadForEdit): more than one would be silently ignored.
                val screenType = spec.screens[route.screen]?.type
                if (screenType == com.magec.dsl.model.ScreenType.DETAIL ||
                    screenType == com.magec.dsl.model.ScreenType.FORM
                ) {
                    errors.add(
                        ValidationError(
                            message = "Route '$routeName' declares ${route.params.size} params but '${route.screen}' only loads one record id",
                            path = "app.yaml:navigation.routes.$routeName.params",
                            suggestion = "Declare a single param (p. ej. {id: string}); el resto se ignoraría en silencio.",
                        )
                    )
                }
            } else if (route.params.isEmpty() &&
                spec.screens[route.screen]?.type == com.magec.dsl.model.ScreenType.DETAIL
            ) {
                // A detail without params never loads its record (the NavGraph
                // only emits loadItem on parameterized routes) and the list tap
                // ("route/id") would match no destination.
                errors.add(
                    ValidationError(
                        message = "Route '$routeName' targets detail screen '${route.screen}' but declares no params",
                        path = "app.yaml:navigation.routes.$routeName.params",
                        suggestion = "Declare a single param (p. ej. {id: string}); sin él el detail nunca carga y el tap de la lista falla.",
                    )
                )
            }
        }
    }

    private fun validateRules(errors: MutableList<ValidationError>) {
        for ((name, expression) in spec.rules) {
            if (expression.isBlank()) {
                errors.add(
                    ValidationError(
                        message = "Rule '$name' has an empty expression",
                        path = "app.yaml:rules.$name",
                    )
                )
            }
        }
    }

    /**
     * F6: every `secret.NAME` reference (plugin config, action params/values,
     * `data.apiKey`) must be declared in `secrets:`. The
     * value's existence is checked at build (.env.local/environment).
     */
    /**
     * `use:` tokens must be known: an unknown token is silently dropped by the
     * manifest generator (no permission declared), so it is a build error.
     */
    private fun validateUseTokens(errors: MutableList<ValidationError>) {
        val known = com.magec.dsl.model.UseCatalog.tokens.toSet()
        spec.use.forEachIndexed { index, token ->
            if (token.trim() !in known) {
                errors.add(
                    ValidationError(
                        message = "Unknown use token '$token'",
                        path = "app.yaml:use[$index]",
                        suggestion = "Known tokens: ${com.magec.dsl.model.UseCatalog.tokens.joinToString(", ")}.",
                    )
                )
            }
        }
    }

    private fun validateSecrets(errors: MutableList<ValidationError>) {
        val refs = mutableListOf<Pair<String, String>>()

        fun collect(value: String?, path: String) {
            if (value == null || !value.startsWith("secret.")) return
            refs.add(value.removePrefix("secret.") to path)
        }

        spec.data?.apiKey?.let { raw ->
            val name = when {
                raw.startsWith("secret:") -> raw.removePrefix("secret:")
                raw.startsWith("secret.") -> raw.removePrefix("secret.")
                else -> null
            }
            if (name != null) refs.add(name to "app.yaml:data.apiKey")
        }

        for ((index, plugin) in spec.plugins.withIndex()) {
            for ((key, value) in plugin.config) {
                collect(value, "app.yaml:plugins[$index].config.$key")
            }
        }

        fun walkActions(actions: List<com.magec.dsl.model.Action>?, base: String) {
            actions.orEmpty().forEachIndexed { index, action ->
                val path = "$base[$index]"
                collect(action.value, "$path.value")
                collect(action.message, "$path.message")
                collect(action.url, "$path.url")
                collect(action.data, "$path.data")
                action.params?.forEach { (key, value) -> collect(value, "$path.params.$key") }
                walkActions(action.onSuccess, "$path.onSuccess")
                walkActions(action.onError, "$path.onError")
            }
        }
        for ((screenName, screen) in spec.screens) {
            walkActions(screen.actions, "app.yaml:screens.$screenName.actions")
            walkActions(screen.onSave, "app.yaml:screens.$screenName.onSave")
            walkActions(screen.onDelete, "app.yaml:screens.$screenName.onDelete")
            // `events:` and `type: plugin` screen `params` also accept
            // secret.X and previously they slipped through only to fail as a Kotlin error.
            screen.events.forEachIndexed { index, subscription ->
                walkActions(
                    subscription.onEvent,
                    "app.yaml:screens.$screenName.events[$index].onEvent",
                )
            }
            screen.params?.forEach { (key, value) ->
                collect(value, "app.yaml:screens.$screenName.params.$key")
            }
        }

        for ((name, path) in refs) {
            when {
                !name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*")) -> errors.add(
                    ValidationError(
                        message = "Invalid secret reference 'secret.$name'",
                        path = path,
                        suggestion = "Secret names are identifiers: letters, digits and '_'.",
                    )
                )
                name !in spec.secrets -> errors.add(
                    ValidationError(
                        message = "Secret '$name' is referenced but not declared in secrets:",
                        path = path,
                        suggestion = "Add '$name' to the secrets: array.",
                    )
                )
            }
        }
    }

    private fun validateComputedFields(errors: MutableList<ValidationError>) {
        for ((entityName, entity) in spec.entities) {
            val computedFields = entity.fields.filter { it.value.computed != null }
            val fieldNames = entity.fields.keys
            for ((fieldName, field) in computedFields) {
                val expression = field.computed ?: continue
                // The generated getter is always `Long` with `.toLong()`: a
                // non-numeric computed passed validation and did not compile.
                if (field.type != FieldType.INT &&
                    field.type != FieldType.DECIMAL &&
                    field.type != FieldType.CURRENCY
                ) {
                    errors.add(
                        ValidationError(
                            message = "Computed field '$fieldName' must be numeric (int, decimal or currency): the generated getter is Long",
                            path = "app.yaml:entities.$entityName.fields.$fieldName",
                            suggestion = "Declare type: int, decimal or currency, or compute text in the screen instead.",
                        )
                    )
                }
                val referencedFields = extractFieldRefs(expression)
                for (ref in referencedFields) {
                    if (ref !in fieldNames) {
                        errors.add(
                            ValidationError(
                                message = "Computed field '$fieldName' references '$ref' which is not a field of '$entityName'",
                                path = "app.yaml:entities.$entityName.fields.$fieldName",
                            )
                        )
                    }
                }
                if (fieldName in referencedFields) {
                    errors.add(
                        ValidationError(
                            message = "Computed field '$fieldName' references itself, creating a cycle",
                            path = "app.yaml:entities.$entityName.fields.$fieldName",
                        )
                    )
                }
            }
            // Ciclos mutuos (a → b → a) entre computados.
            val graph = computedFields.mapValues { (_, field) ->
                extractFieldRefs(field.computed ?: "")
            }
            detectComputedCycles(entityName, graph, errors)
        }
    }

    /** DFS with cycle detection between computed fields of an entity. */
    private fun detectComputedCycles(
        entityName: String,
        graph: Map<String, List<String>>,
        errors: MutableList<ValidationError>,
    ) {
        val visiting = mutableSetOf<String>()
        val done = mutableSetOf<String>()
        val reported = mutableSetOf<String>()

        fun visit(node: String, path: MutableList<String>) {
            if (node in done) return
            if (node in visiting) {
                val start = path.indexOf(node).coerceAtLeast(0)
                val cycle = path.subList(start, path.size) + node
                if (reported.add(cycle.sorted().joinToString(","))) {
                    errors.add(
                        ValidationError(
                            message = "Computed fields form a cycle: ${cycle.joinToString(" -> ")}",
                            path = "app.yaml:entities.$entityName.fields.${cycle.first()}",
                            suggestion = "Break the cycle: un computed no puede depender (directa o indirectamente) de sí mismo.",
                        )
                    )
                }
                return
            }
            visiting += node
            path += node
            for (ref in graph[node].orEmpty()) {
                if (ref in graph) visit(ref, path)
            }
            path.removeAt(path.size - 1)
            visiting -= node
            done += node
        }

        for (node in graph.keys) visit(node, mutableListOf())
    }

    /**
     * `settings.<leaf>` leaves in a raw SEL (without `=`). Like
     * [extractFieldRefs], string literals do not count.
     */
    private fun extractSettingsRefs(expression: String): List<String> {
        val withoutStrings = expression
            .replace(Regex("\"([^\"\\\\]|\\\\.)*\""), " ")
            .replace(Regex("'([^'\\\\]|\\\\.)*'"), " ")
        return Regex("settings\\.([A-Za-z][A-Za-z0-9_]*)")
            .findAll(withoutStrings)
            .map { it.groupValues[1] }
            .toList()
    }

    /**
     * `settings.*` in SEL: valid in actions of detail/form/
     * wizard screens (the codegen reads the live value from the DataStore), blocking if the
     * leaf does not exist or when used where there is no snapshot (computed, summaries
     * y widgets de dashboard corren en ViewModel/entidad, sin composable).
     */
    private fun validateSettingsRefs(errors: MutableList<ValidationError>) {
        fun checkSel(value: String?, path: String, screenType: com.magec.dsl.model.ScreenType, screenName: String, selMarker: Boolean) {
            if (value == null) return
            // value/message/url/data/params carry `=` when they are SEL; the
            // visibleIf/enabledIf conditions are always SEL.
            if (selMarker && !(value.length > 1 && value.startsWith("="))) return
            val expression = if (selMarker) value.removePrefix("=") else value
            for (leaf in extractSettingsRefs(expression)) {
                val known = spec.settings.keys.firstOrNull { it.equals(leaf, ignoreCase = true) }
                when {
                    screenType !in callCapableScreenTypes -> errors.add(
                        ValidationError(
                            message = "'settings.$leaf' is not supported on '${screenType.name.lowercase()}' screens yet",
                            path = path,
                            suggestion = "Use settings.* in detail, form or wizard actions (screen '$screenName' is ${screenType.name.lowercase()}).",
                        )
                    )
                    known == null -> errors.add(
                        ValidationError(
                            message = "Unknown setting '$leaf'",
                            path = path,
                            suggestion = if (spec.settings.isEmpty()) {
                                "No settings declared; add them under top-level 'settings:' first."
                            } else {
                                "Declared settings: ${spec.settings.keys.joinToString(", ")}."
                            },
                        )
                    )
                }
            }
        }
        fun walkAction(
            action: com.magec.dsl.model.Action,
            path: String,
            screenType: com.magec.dsl.model.ScreenType,
            screenName: String,
        ) {
            checkSel(action.value, "$path.value", screenType, screenName, true)
            checkSel(action.message, "$path.message", screenType, screenName, true)
            checkSel(action.url, "$path.url", screenType, screenName, true)
            checkSel(action.data, "$path.data", screenType, screenName, true)
            action.params?.forEach { (key, value) -> checkSel(value, "$path.params.$key", screenType, screenName, true) }
            checkSel(action.visibleIf, "$path.visibleIf", screenType, screenName, false)
            checkSel(action.enabledIf, "$path.enabledIf", screenType, screenName, false)
            action.onSuccess?.forEachIndexed { index, nested -> walkAction(nested, "$path.onSuccess[$index]", screenType, screenName) }
            action.onError?.forEachIndexed { index, nested -> walkAction(nested, "$path.onError[$index]", screenType, screenName) }
        }
        for ((screenName, screen) in spec.screens) {
            val basePath = "app.yaml:screens.$screenName"
            screen.actions.forEachIndexed { index, action ->
                walkAction(action, "$basePath.actions[$index]", screen.type, screenName)
            }
            for ((listName, list) in listOf("onSave" to screen.onSave, "onDelete" to screen.onDelete)) {
                list.orEmpty().forEachIndexed { index, action ->
                    walkAction(action, "$basePath.$listName[$index]", screen.type, screenName)
                }
            }
            screen.events.forEachIndexed { index, subscription ->
                subscription.onEvent.forEachIndexed { eventIndex, action ->
                    walkAction(action, "$basePath.events[$index].onEvent[$eventIndex]", screen.type, screenName)
                }
            }
            // `type: plugin` screen params are static (they travel as
            // literals to the plugin): a `settings.*` would arrive as text.
            screen.params?.forEach { (key, value) ->
                if (value.length > 1 && value.startsWith("=") && extractSettingsRefs(value.removePrefix("=")).isNotEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "'settings.*' is not supported in plugin screen params yet (screen '$screenName')",
                            path = "$basePath.params.$key",
                            suggestion = "Plugin screen params are static; use settings.* in detail, form or wizard actions.",
                        )
                    )
                }
            }
        }
        for ((entityName, entity) in spec.entities) {
            for ((fieldName, field) in entity.fields) {
                val computed = field.computed ?: continue
                if (extractSettingsRefs(computed).isNotEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "'settings.*' is not supported in computed fields yet (entity '$entityName', field '$fieldName')",
                            path = "app.yaml:entities.$entityName.fields.$fieldName",
                            suggestion = "Use settings.* in detail, form or wizard actions, where it reads the live value.",
                        )
                    )
                }
            }
        }
        for ((screenName, screen) in spec.screens) {
            for ((summaryKey, summaryConfig) in screen.summary) {
                if (extractSettingsRefs(summaryConfig.expression).isNotEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "'settings.*' is not supported in summary expressions yet (screen '$screenName', summary '$summaryKey')",
                            path = "app.yaml:screens.$screenName.summary.$summaryKey.expression",
                            suggestion = "Filter by entity fields; settings.* works in detail, form or wizard actions.",
                        )
                    )
                }
            }
            if (screen.type == com.magec.dsl.model.ScreenType.DASHBOARD) {
                screen.widgets.forEachIndexed { index, widget ->
                    val widgetExpression = widget.expression
                    if (widgetExpression != null && extractSettingsRefs(widgetExpression).isNotEmpty()) {
                        errors.add(
                            ValidationError(
                                message = "'settings.*' is not supported in dashboard widget expressions yet (screen '$screenName')",
                                path = "app.yaml:screens.$screenName.widgets[$index].expression",
                                suggestion = "Aggregate by entity fields; settings.* works in detail, form or wizard actions.",
                            )
                        )
                    }
                }
            }
        }
    }

    private fun extractFieldRefs(expression: String): List<String> {
        // Los literales de string no son referencias: `status == "Active"`
        // must not require a field named Active.
        val withoutStrings = expression
            .replace(Regex("\"([^\"\\\\]|\\\\.)*\""), " ")
            .replace(Regex("'([^'\\\\]|\\\\.)*'"), " ")
        val identifiers = Regex("[a-zA-Z_][a-zA-Z0-9_]*")
            .findAll(withoutStrings)
            .map { it.value }
            .filter { !KEYWORDS.contains(it) }
            .filter { !DATE_PROPERTIES.contains(it) }
            .filter { it != "settings" }
            .toList()
        return identifiers
    }

    companion object {
        /**
         * Properties every generated entity carries (id plus audit timestamps,
         * see the entity generator). Sort may reference them even when they
         * are absent from the declared `fields:` map.
         */
        val AUTO_FIELDS = setOf("id", "createdAt", "updatedAt")
        /**
         * Maximum nesting depth of `onSuccess`/`onError` chains. Six levels
         * cover real orchestrations (e.g. encode → search → extract id →
         * fetch streams → play) without generating unreadable code.
         */
        const val MAX_CHAIN_DEPTH = 6

        /** Kotlin words that cannot be used as plain identifiers in the
         *  positions Magec emits (class names, properties, functions). */
        private val KOTLIN_KEYWORDS = setOf(
            // hard keywords
            "as", "break", "class", "continue", "do", "else", "false", "for",
            "fun", "if", "in", "interface", "is", "null", "object", "package",
            "return", "super", "this", "throw", "true", "try", "typealias",
            "typeof", "val", "var", "when", "while",
            // modifier keywords emitted as declaration names
            "data", "sealed", "open", "abstract", "internal", "enum",
            "annotation", "companion", "inline", "suspend", "operator",
            "infix", "const", "lateinit", "vararg", "out", "override",
            "final", "public", "private", "protected", "init",
        )

        private val DETAIL_SUPPORTED_ACTIONS = setOf(
            com.magec.dsl.model.ActionType.NAVIGATE,
            com.magec.dsl.model.ActionType.DELETE,
            com.magec.dsl.model.ActionType.SET,
            com.magec.dsl.model.ActionType.BACK,
            com.magec.dsl.model.ActionType.CALL,
            com.magec.dsl.model.ActionType.SHOW_DIALOG,
            com.magec.dsl.model.ActionType.SHOW_CHOOSE,
            com.magec.dsl.model.ActionType.REQUEST_PERMISSION,
        )

        /** Buttons the codegen really emits in form/wizard. */
        private val FORM_SUPPORTED_ACTIONS = setOf(
            com.magec.dsl.model.ActionType.CALL,
            com.magec.dsl.model.ActionType.SHOW_DIALOG,
            com.magec.dsl.model.ActionType.SHOW_CHOOSE,
            com.magec.dsl.model.ActionType.REQUEST_PERMISSION,
        )

        /** Actions with real effect in a list (the FAB). */
        private val LIST_SUPPORTED_ACTIONS = setOf(
            com.magec.dsl.model.ActionType.NAVIGATE,
        )

        /** Actions with real effect in onSave/onDelete (save/delete/back). */
        private val FORM_SAVE_ACTIONS = setOf(
            com.magec.dsl.model.ActionType.SAVE,
            com.magec.dsl.model.ActionType.CALL,
            com.magec.dsl.model.ActionType.DELETE,
            com.magec.dsl.model.ActionType.BACK,
        )

        /** List UiState props a summary must not shadow. */
        private val LIST_UISTATE_RESERVED = setOf("items", "searchQuery", "activeFilters")

        /** Propiedades de fecha/hora usadas en SEL (`date.month`): no son campos. */
        private val DATE_PROPERTIES = setOf(
            "month", "day", "year", "hour", "minute", "second",
            "weekday", "week", "dayOfMonth", "monthValue", "yearMonth",
        )

        private val KEYWORDS = setOf(
            "true", "false", "null", "empty", "and", "or", "not",
            "today", "now", "sum", "count", "avg", "min", "max",
            "where", "orderBy", "asc", "desc", "limit", "settings",
            "item", "state", "isEmpty", "size", "plusDays", "minusDays",
            "upper", "lower", "contains", "startsWith", "endsWith",
            "length", "trim", "abs", "round", "ceil", "floor",
            "toString", "toInt", "toDecimal",
        )

        private fun levenshtein(a: String, b: String): Int {
            val m = a.length
            val n = b.length
            val dp = Array(m + 1) { IntArray(n + 1) }
            for (i in 0..m) dp[i][0] = i
            for (j in 0..n) dp[0][j] = j
            for (i in 1..m) {
                for (j in 1..n) {
                    dp[i][j] = if (a[i - 1] == b[j - 1]) dp[i - 1][j - 1]
                    else 1 + minOf(dp[i - 1][j], dp[i][j - 1], dp[i - 1][j - 1])
                }
            }
            return dp[m][n]
        }
    }
}