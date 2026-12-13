# Design: MiniAppAction

## Overview

The MiniAppAction component manages mini-app actions. It lets mini-apps define actions in YAML (navigate, save, delete, etc.) and execute them at runtime.

## Responsibilities

1. **Load** actions defined in YAML
2. **Run** actions at runtime
3. **Manage** the navigation flow
4. **Validate** the actions structure

## Architecture

```
MiniAppAction
├── ActionParser (YAML → Action)
├── ActionExecutor (ejecutor actions)
└── ActionValidator (validator actions)
```

## Flow action

```
1. MiniAppAction.load(screen)
   └── Parse the screen actions
   └── Return List<Action>
   
2. MiniAppAction.execute(action, context)
   └── when action.type:
       └── NAVIGATE → navController.navigate(action.route)
       └── BACK → navController.popBackStack()
       └── SAVE → save data
       └── DELETE → delete data
       └── SET → set value
       └── CALL_PLUGIN → run plugin action
       └── OPEN_URL → open URL
       └── SHARE → sharing
       └── LOGOUT → log out
       └── SHOW_SNACKBAR → show snackbar
       └── SHOW_DIALOG → show dialog
       └── REFRESH → update
       └── SUBMIT_FORM → send form
```

## Components

### MiniAppAction

```kotlin
class MiniAppAction(
    private val actionParser: ActionParser,
    private val actionExecutor: ActionExecutor
) {
    /**
     * Loads to screen actions.
     */
    fun load(screen: Screen): List<Action> {
        return screen.actions
    }
    
    /**
     * Runs an action.
     */
    suspend fun execute(action: Action, context: ActionContext) {
        actionExecutor.execute(action, context)
    }
    
    /**
     * Runs to list actions.
     */
    suspend fun executeAll(actions: List<Action>, context: ActionContext) {
        actions.forEach { execute(it, context) }
    }
    
    /**
     * Validates an action.
     */
    fun validate(action: Action): Boolean {
        return action.type != null
    }
}
```

### ActionParser

```kotlin
class ActionParser {
    private val yaml = Yaml()
    
    fun parse(yamlString: String): List<Action> {
        val data = yaml.load<List<Map<String, Any>>>(yamlString)
        
        return data.map { actionData ->
            Action(
                type = parseActionType(actionData["type"] as? String),
                label = actionData["label"] as? String,
                icon = actionData["icon"] as? String,
                route = actionData["route"] as? String,
                field = actionData["field"] as? String,
                value = actionData["value"] as? String,
                confirm = actionData["confirm"] as? String,
                visibleIf = actionData["visibleIf"] as? String,
                enabledIf = actionData["enabledIf"] as? String,
                message = actionData["message"] as? String,
                onSuccess = parseActions(actionData["onSuccess"] as? List<Map<String, Any>>),
                onError = parseActions(actionData["onError"] as? List<Map<String, Any>>)
            )
        }
    }
    
    private fun parseActionType(type: String?): ActionType {
        return when (type) {
            "navigate" -> ActionType.NAVIGATE
            "back" -> ActionType.BACK
            "save" -> ActionType.SAVE
            "delete" -> ActionType.DELETE
            "set" -> ActionType.SET
            "callPlugin" -> ActionType.CALL_PLUGIN
            "openUrl" -> ActionType.OPEN_URL
            "share" -> ActionType.SHARE
            "logout" -> ActionType.LOGOUT
            "showSnackbar" -> ActionType.SHOW_SNACKBAR
            "showDialog" -> ActionType.SHOW_DIALOG
            "refresh" -> ActionType.REFRESH
            "submitForm" -> ActionType.SUBMIT_FORM
            else -> ActionType.UNKNOWN
        }
    }
    
    private fun parseActions(data: List<Map<String, Any>>?): List<Action> {
        return data?.map { actionData ->
            Action(
                type = parseActionType(actionData["type"] as? String),
                label = actionData["label"] as? String,
                icon = actionData["icon"] as? String,
                route = actionData["route"] as? String,
                field = actionData["field"] as? String,
                value = actionData["value"] as? String,
                confirm = actionData["confirm"] as? String,
                visibleIf = actionData["visibleIf"] as? String,
                enabledIf = actionData["enabledIf"] as? String,
                message = actionData["message"] as? String
            )
        } ?: emptyList()
    }
}
```

### ActionExecutor

```kotlin
class ActionExecutor(
    private val navController: NavController,
    private val pluginRegistry: PluginRegistry
) {
    suspend fun execute(action: Action, context: ActionContext) {
        when (action.type) {
            ActionType.NAVIGATE -> {
                navController.navigate(action.route ?: "")
            }
            ActionType.BACK -> {
                navController.popBackStack()
            }
            ActionType.SAVE -> {
                // Save data
            }
            ActionType.DELETE -> {
                // Delete data
            }
            ActionType.SET -> {
                // Set value
            }
            ActionType.CALL_PLUGIN -> {
                val result = pluginRegistry.dispatchAction(
                    "${action.field}.${action.route}",
                    ActionInput(context.formValues)
                )
                // Handle result
            }
            ActionType.OPEN_URL -> {
                // Open URL
            }
            ActionType.SHARE -> {
                // Sharing
            }
            ActionType.LOGOUT -> {
                // log out
            }
            ActionType.SHOW_SNACKBAR -> {
                // Show snackbar
            }
            ActionType.SHOW_DIALOG -> {
                // Show dialog
            }
            ActionType.REFRESH -> {
                // Update
            }
            ActionType.SUBMIT_FORM -> {
                // Send form
            }
            ActionType.UNKNOWN -> {
                // Action desconocida
            }
        }
    }
}
```

### Action

```kotlin
data class Action(
    val type: ActionType?,
    val label: String? = null,
    val icon: String? = null,
    val route: String? = null,
    val field: String? = null,
    val value: String? = null,
    val confirm: String? = null,
    val visibleIf: String? = null,
    val enabledIf: String? = null,
    val message: String? = null,
    val onSuccess: List<Action>? = null,
    val onError: List<Action>? = null
)

enum class ActionType {
    NAVIGATE,
    BACK,
    SAVE,
    DELETE,
    SET,
    CALL_PLUGIN,
    OPEN_URL,
    SHARE,
    LOGOUT,
    SHOW_SNACKBAR,
    SHOW_DIALOG,
    REFRESH,
    SUBMIT_FORM,
    UNKNOWN
}

data class ActionContext(
    val entityId: String? = null,
    val formValues: Map<String, Any?> = emptyMap(),
    val pluginResult: Map<String, Any?>? = null
)
```

## Integration with MiniAppScreen

```kotlin
@Composable
fun MiniAppScreen(
    route: String,
    navController: NavController
) {
    val interpreter = remember { getMiniAppInterpreter() }
    val actionManager = remember { getMiniAppAction() }
    
    var screen by remember { mutableStateOf<Screen?>(null) }
    
    LaunchedEffect(route) {
        val (miniAppId, screenId) = parseRoute(route)
        screen = interpreter.load(miniAppId, screenId)
    }
    
    // Render screen with actions
    screen?.let { screen ->
        interpreter.Render(screen, actionManager)
    }
}
```

## Example actions in YAML

```yaml
actions:
  - type: navigate
    icon: add
    route: form
  - type: navigate
    label: Edit
    icon: edit
    route: form
  - type: delete
    label: Delete
    icon: delete
    confirm: "Delete this item?"
  - type: callPlugin
    plugin: payments
    action: checkout
    params:
      amount: 100
      currency: USD
```

## Error handling

```kotlin
sealed class ActionException(message: String) : Exception(message) {
    class ActionNotFound(message: String) : ActionException(message)
    class InvalidAction(message: String) : ActionException(message)
    class ExecutionFailed(message: String) : ActionException(message)
}
```

## Performance

### Objetivos

- **Actions load:** < 5ms
- **Actions execution:** < 10ms

### Optimizations

1. **Cache actions** - actions in memory
2. **lazy loading** - load only when to needs
3. **incremental validation** - validate only actions modificadas

## Security

1. **Validation structure** - actions valid
2. **size limit** - files YAML < 100KB
3. **Sandbox** - mini-apps cannot access native code

## Next steps

1. Implement `MiniAppAction`
2. Implement `ActionParser`
3. Implement `ActionExecutor`
4. Integrate with `MiniAppScreen`
5. Tests unitarios
