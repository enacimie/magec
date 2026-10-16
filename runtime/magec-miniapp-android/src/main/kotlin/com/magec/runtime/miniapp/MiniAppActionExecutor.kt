package com.magec.runtime.miniapp

import com.magec.runtime.data.ConditionEval
import com.magec.runtime.plugin.ActionResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Efectos que una acción de mini-app produce en la UI del anfitrión. */
sealed interface MiniAppEffect {
    data class SetField(val field: String, val value: String) : MiniAppEffect
    data class RecordUpdated(val field: String) : MiniAppEffect
    data class Navigate(val route: String) : MiniAppEffect
    data object Back : MiniAppEffect
    data class Snackbar(val message: String) : MiniAppEffect
    data class Dialog(val title: String, val message: String) : MiniAppEffect
    data class OpenUrl(val url: String) : MiniAppEffect
    data class Share(val text: String) : MiniAppEffect
}

/**
 * Resolución de valores de params. Pura (JVM-testable).
 *
 * Mismo vocabulario que app.yaml:
 * - `=campo` → valor del campo (estado del formulario o del registro)
 * - `${result.clave}` (solo en cadenas) → dato del último resultado
 * - `${event.clave}` (solo en onEvent) → dato del evento que disparó
 * - el resto, literal
 */
object MiniAppActionParams {

    private val RESULT_TEMPLATE = Regex("\\$\\{result\\.([A-Za-z0-9_]+)}")
    private val EVENT_TEMPLATE = Regex("\\$\\{event\\.([A-Za-z0-9_]+)}")

    fun resolve(
        raw: String,
        fields: Map<String, String>,
        result: ActionResult?,
        event: Map<String, String>? = null,
    ): String = when {
        raw.length > 1 && raw.startsWith("=") -> fields[raw.substring(1).trim()] ?: ""
        raw.contains("\${") -> {
            val withResult = RESULT_TEMPLATE.replace(raw) { match ->
                resultValue(result, match.groupValues[1])
            }
            EVENT_TEMPLATE.replace(withResult) { match ->
                event?.get(match.groupValues[1]) ?: ""
            }
        }

        else -> raw
    }

    private fun resultValue(result: ActionResult?, key: String): String =
        (result as? ActionResult.Success)?.data?.get(key)?.toString() ?: ""
}

/**
 * Ejecutor de acciones de pantallas de mini-app.
 *
 * El transporte se inyecta ([dispatch]): en producción despacha contra el
 * `PluginRegistry` real del anfitrión; en tests permite verificar el
 * encadenado (`${result.x}`, `=campo`, onSuccess/onError) sin Android.
 */
class MiniAppActionExecutor(
    private val controller: MiniAppScreenController,
    private val dispatch: suspend (String, Map<String, Any?>) -> ActionResult,
) {

    /** Entorno de ejecución: pantalla, registro y campos disponibles. */
    data class Environment(
        val miniAppId: String,
        val screen: MiniAppScreen,
        val recordId: String? = null,
        /** Campos del formulario o del registro, ya en texto. */
        val fields: Map<String, String> = emptyMap(),
    )

    /** Ejecuta una acción (y su cadena) devolviendo los efectos para la UI. */
    suspend fun run(action: MiniAppAction, environment: Environment): List<MiniAppEffect> =
        run(listOf(action), environment, result = null, depth = 0)

    /**
     * Ejecuta la cadena `onEvent` de una suscripción con los datos del
     * evento (`${event.clave}`). Dentro de llamadas anidadas sigue
     * disponible junto al `${result.x}` más interno.
     */
    suspend fun runEvent(
        actions: List<MiniAppAction>,
        environment: Environment,
        eventData: Map<String, String>,
    ): List<MiniAppEffect> = run(actions, environment, result = null, event = eventData, depth = 0)

    private suspend fun run(
        actions: List<MiniAppAction>,
        environment: Environment,
        result: ActionResult?,
        depth: Int,
        event: Map<String, String>? = null,
    ): List<MiniAppEffect> {
        if (depth > MAX_DEPTH) {
            return listOf(
                MiniAppEffect.Snackbar("Cadena de acciones demasiado profunda (máximo $MAX_DEPTH niveles)")
            )
        }
        val effects = mutableListOf<MiniAppEffect>()
        for (action in actions) {
            effects += when (action.type) {
                MiniAppActionType.CALL -> call(action, environment, result, depth, event)
                MiniAppActionType.SET -> set(action, environment, result, event)
                MiniAppActionType.NAVIGATE -> navigate(action, environment)
                MiniAppActionType.BACK -> listOf(MiniAppEffect.Back)
                MiniAppActionType.OPEN_URL -> {
                    val url = MiniAppActionParams.resolve(action.url.orEmpty(), environment.fields, result, event)
                    if (url.isBlank()) missing("openUrl", "url") else listOf(MiniAppEffect.OpenUrl(url))
                }

                MiniAppActionType.SHARE -> {
                    val text = MiniAppActionParams.resolve(action.value.orEmpty(), environment.fields, result, event)
                    if (text.isBlank()) missing("share", "value") else listOf(MiniAppEffect.Share(text))
                }

                MiniAppActionType.SNACKBAR -> listOf(
                    MiniAppEffect.Snackbar(
                        MiniAppActionParams.resolve(action.message.orEmpty(), environment.fields, result, event)
                    )
                )
                MiniAppActionType.IF -> ifAction(action, environment, result, depth, event)
                MiniAppActionType.SHOW_DIALOG -> {
                    val message = MiniAppActionParams.resolve(action.message.orEmpty(), environment.fields, result, event)
                    if (message.isBlank()) {
                        missing("showDialog", "message")
                    } else {
                        val title = action.title?.let {
                            MiniAppActionParams.resolve(it, environment.fields, result, event)
                        } ?: ""
                        listOf(MiniAppEffect.Dialog(title, message))
                    }
                }
                // Defensa: el host intercepta `requestPermission` con el
                // diálogo del sistema y ejecuta las ramas; aquí no hay
                // launcher posible (verificado en la instalación).
                MiniAppActionType.REQUEST_PERMISSION -> listOf(
                    MiniAppEffect.Snackbar(
                        "requestPermission solo funciona como botón de pantalla, no dentro de cadenas"
                    )
                )
                // Defensa: `showChoose` lo intercepta el host como botón
                // (diálogo autocontenido con sus ramas); dentro de cadenas no
                // hay composición donde mostrarlo.
                MiniAppActionType.SHOW_CHOOSE -> listOf(
                    MiniAppEffect.Snackbar(
                        "showChoose solo funciona como botón de pantalla, no dentro de cadenas"
                    )
                )
            }
        }
        return effects
    }

    private suspend fun call(
        action: MiniAppAction,
        environment: Environment,
        result: ActionResult?,
        depth: Int,
        event: Map<String, String>? = null,
    ): List<MiniAppEffect> {
        val plugin = action.plugin?.trim().orEmpty()
        val actionId = action.action?.trim().orEmpty()
        if (plugin.isEmpty() || actionId.isEmpty()) {
            return missing("call", "plugin y action")
        }

        val params = action.params.mapValues { (_, raw) ->
            MiniAppActionParams.resolve(raw, environment.fields, result, event) as Any?
        }
        return when (val outcome = dispatch("$plugin.$actionId", params)) {
            is ActionResult.Success ->
                run(action.onSuccess, environment, outcome, depth + 1, event)

            is ActionResult.Error -> {
                // `onError` absent (`null`) → default snackbar;
                // explicit `onError: []` → deliberate silence.
                val onError = action.onError
                if (onError == null) listOf(MiniAppEffect.Snackbar(outcome.message))
                else run(onError, environment, outcome, depth + 1, event)
            }
        }
    }

    private fun set(
        action: MiniAppAction,
        environment: Environment,
        result: ActionResult?,
        event: Map<String, String>? = null,
    ): List<MiniAppEffect> {
        val field = action.field?.trim().orEmpty()
        if (field.isEmpty()) return missing("set", "field")

        val value = MiniAppActionParams.resolve(action.value.orEmpty(), environment.fields, result, event)
        val isForm = environment.screen.type == MiniAppScreenType.FORM ||
            environment.screen.type == MiniAppScreenType.WIZARD

        if (isForm || environment.recordId == null) {
            return listOf(MiniAppEffect.SetField(field, value))
        }

        val entity = environment.screen.entity
            ?: return listOf(MiniAppEffect.Snackbar("La pantalla '${environment.screen.label ?: ""}' no tiene entidad donde guardar"))

        return try {
            controller.saveRecord(
                miniAppId = environment.miniAppId,
                screen = environment.screen,
                values = environment.fields + (field to value),
                recordId = environment.recordId,
            )
            listOf(MiniAppEffect.RecordUpdated(field))
        } catch (e: MiniAppException) {
            listOf(MiniAppEffect.Snackbar(e.message ?: "No se pudo guardar"))
        }
    }

    private fun navigate(action: MiniAppAction, environment: Environment): List<MiniAppEffect> {
        val route = action.route?.trim().orEmpty()
        if (route.isEmpty()) return missing("navigate", "route")
        // Ruta relativa: "form" → "<miniAppId>/form" (mismo vocabulario que app.yaml).
        val resolved = if (route.contains('/')) route else "${environment.miniAppId}/$route"
        return listOf(MiniAppEffect.Navigate(resolved))
    }

    private suspend fun ifAction(
        action: MiniAppAction,
        environment: Environment,
        result: ActionResult?,
        depth: Int,
        event: Map<String, String>?,
    ): List<MiniAppEffect> {
        val left = MiniAppActionParams.resolve(action.left.orEmpty(), environment.fields, result, event)
        val op = action.op?.trim().orEmpty()
        val right = action.right?.let {
            MiniAppActionParams.resolve(it, environment.fields, result, event)
        }
        if (op.isEmpty()) return missing("if", "op")
        val matches = try {
            ConditionEval.compare(left, op, right)
        } catch (e: IllegalArgumentException) {
            return listOf(MiniAppEffect.Snackbar("Invalid 'if' action: ${e.message}"))
        }
        val branch = if (matches) action.thenActions else action.elseActions
        return run(branch.orEmpty(), environment, result, depth + 1, event)
    }

    private fun missing(type: String, what: String): List<MiniAppEffect> =
        listOf(MiniAppEffect.Snackbar("Acción '$type' sin $what"))

    companion object {
        /** Same as app.yaml: chains up to 6 levels. */
        const val MAX_DEPTH = 6
    }
}

/** Campos de un registro JSON en texto (para `=campo`). */
fun JsonObject.textFields(): Map<String, String> =
    entries.associate { (key, value) ->
        key to (runCatching { value.jsonPrimitive.content }.getOrElse { value.toString() })
    }
