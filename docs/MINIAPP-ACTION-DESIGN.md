# Diseño: MiniAppAction

## Visión general

El MiniAppAction es el componente que gestiona las acciones de las mini-apps. Permite que las mini-apps definan acciones en YAML (navegar, guardar, eliminar, etc.) y las ejecuten en runtime.

## Responsabilidades

1. **Cargar** acciones definidas en YAML
2. **Ejecutar** acciones en runtime
3. **Gestionar** el flujo de navegación
4. **Validar** la estructura de las acciones

## Arquitectura

```
MiniAppAction
├── ActionParser (YAML → Action)
├── ActionExecutor (ejecutor de acciones)
└── ActionValidator (validador de acciones)
```

## Flujo de acción

```
1. MiniAppAction.load(screen)
   └── Parsear acciones de la pantalla
   └── Retornar List<Action>
   
2. MiniAppAction.execute(action, context)
   └── cuando action.type:
       └── NAVIGATE → navController.navigate(action.route)
       └── BACK → navController.popBackStack()
       └── SAVE → guardar datos
       └── DELETE → eliminar datos
       └── SET → establecer valor
       └── CALL_PLUGIN → ejecutar acción de plugin
       └── OPEN_URL → abrir URL
       └── SHARE → compartir
       └── LOGOUT → cerrar sesión
       └── SHOW_SNACKBAR → mostrar snackbar
       └── SHOW_DIALOG → mostrar diálogo
       └── REFRESH → actualizar
       └── SUBMIT_FORM → enviar formulario
```

## Componentes

### MiniAppAction

```kotlin
class MiniAppAction(
    private val actionParser: ActionParser,
    private val actionExecutor: ActionExecutor
) {
    /**
     * Carga las acciones de una pantalla.
     */
    fun load(screen: Screen): List<Action> {
        return screen.actions
    }
    
    /**
     * Ejecuta una acción.
     */
    suspend fun execute(action: Action, context: ActionContext) {
        actionExecutor.execute(action, context)
    }
    
    /**
     * Ejecuta una lista de acciones.
     */
    suspend fun executeAll(actions: List<Action>, context: ActionContext) {
        actions.forEach { execute(it, context) }
    }
    
    /**
     * Valida una acción.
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
                // Guardar datos
            }
            ActionType.DELETE -> {
                // Eliminar datos
            }
            ActionType.SET -> {
                // Establecer valor
            }
            ActionType.CALL_PLUGIN -> {
                val result = pluginRegistry.dispatchAction(
                    "${action.field}.${action.route}",
                    ActionInput(context.formValues)
                )
                // Manejar resultado
            }
            ActionType.OPEN_URL -> {
                // Abrir URL
            }
            ActionType.SHARE -> {
                // Compartir
            }
            ActionType.LOGOUT -> {
                // Cerrar sesión
            }
            ActionType.SHOW_SNACKBAR -> {
                // Mostrar snackbar
            }
            ActionType.SHOW_DIALOG -> {
                // Mostrar diálogo
            }
            ActionType.REFRESH -> {
                // Actualizar
            }
            ActionType.SUBMIT_FORM -> {
                // Enviar formulario
            }
            ActionType.UNKNOWN -> {
                // Acción desconocida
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

## Integración con MiniAppScreen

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
    
    // Renderizar pantalla con acciones
    screen?.let { screen ->
        interpreter.Render(screen, actionManager)
    }
}
```

## Ejemplo de acciones en YAML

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

## Manejo de errores

```kotlin
sealed class ActionException(message: String) : Exception(message) {
    class ActionNotFound(message: String) : ActionException(message)
    class InvalidAction(message: String) : ActionException(message)
    class ExecutionFailed(message: String) : ActionException(message)
}
```

## Rendimiento

### Objetivos

- **Carga de acciones:** < 5ms
- **Ejecución de acciones:** < 10ms

### Optimizaciones

1. **Caché de acciones** — acciones en memoria
2. **Lazy loading** — cargar solo cuando se necesita
3. **Validación incremental** — validar solo acciones modificadas

## Seguridad

1. **Validación de estructura** — acciones válidas
2. **Límite de tamaño** — archivos YAML < 100KB
3. **Sandbox** — las mini-apps no pueden acceder a código nativo

## Próximos pasos

1. Implementar `MiniAppAction`
2. Implementar `ActionParser`
3. Implementar `ActionExecutor`
4. Integrar con `MiniAppScreen`
5. Tests unitarios
