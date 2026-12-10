package com.magec.runtime.miniapp

/**
 * Verificación de capacidades de una mini-app contra el anfitrión.
 *
 * Pura (JVM-testable): recibe el conjunto de plugins que la app tiene
 * compilados (`PluginRegistry.registeredIds()`), no los consulta.
 *
 * Dos reglas:
 * 1. Toda capacidad declarada en `uses:` debe existir en el anfitrión.
 * 2. Toda pantalla `type: plugin`, toda acción `call` y toda suscripción
 *    `events:` debe referenciar un plugin **declarado también en `uses:`**
 *    (nada de capacidades implícitas).
 */
object MiniAppCapabilities {

    /** Tipos de pantalla con runtime de acciones (las únicas con eventos). */
    val eventCapableTypes = setOf(
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Tipos de pantalla que renderizan componentes embebidos. */
    val componentCapableTypes = setOf(
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Tipos de pantalla que renderizan botones `requestPermission`. */
    val permissionCapableTypes = setOf(
        MiniAppScreenType.LIST,
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Tipos de pantalla que renderizan botones `showChoose`. */
    val chooseCapableTypes = setOf(
        MiniAppScreenType.LIST,
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Rango de `throttleMs` (0 = cada evento). */
    val throttleRange = 0L..60_000L

    /** `sensors.motion` exige muestreo: sin él la cadena correría a ritmo de sensor. */
    val throttledEvents = setOf("sensors.motion")

    /** Plugins referenciados por las pantallas de una mini-app. */
    fun referencedPlugins(screens: Map<String, MiniAppScreen>): Set<String> =
        screens.values.flatMap { screen ->
            val fromScreen = listOfNotNull(screen.plugin?.trim()?.takeIf(String::isNotEmpty))
            val fromActions = screen.actions.flatMap(::actionPlugins)
            val fromEvents = screen.events.mapNotNull { it.plugin?.trim()?.takeIf(String::isNotEmpty) }
            val fromComponents = screen.fieldComponents.mapNotNull {
                it.plugin?.trim()?.takeIf(String::isNotEmpty)
            }
            fromScreen + fromActions + fromEvents + fromComponents
        }.toSet()

    private fun actionPlugins(action: MiniAppAction): List<String> {
        val own = listOfNotNull(action.plugin?.trim()?.takeIf(String::isNotEmpty))
        return own + action.onSuccess.flatMap(::actionPlugins) +
            action.onError.orEmpty().flatMap(::actionPlugins) +
            action.thenActions.orEmpty().flatMap(::actionPlugins) +
            action.elseActions.orEmpty().flatMap(::actionPlugins)
    }

    /**
     * Verifica `uses` + referencias de pantallas contra los plugins del
     * anfitrión. Devuelve el conjunto efectivo de capacidades o un error
     * con **todas** las carencias (no solo la primera).
     */
    fun verify(
        uses: List<String>,
        referenced: Set<String>,
        available: Set<String>,
    ): Result<Set<String>> {
        val declared = uses.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val undeclared = referenced - declared
        val missing = (declared + referenced) - available

        val problems = buildList {
            if (undeclared.isNotEmpty()) {
                add(
                    "pantallas que usan plugins sin declararlos en 'uses': " +
                        undeclared.sorted().joinToString(", ")
                )
            }
            if (missing.isNotEmpty()) {
                add(
                    "capacidades que esta app no incluye: " +
                        missing.sorted().joinToString(", ") +
                        " (añádelas a plugins: en app.yaml y reconstruye la app)"
                )
            }
        }

        return if (problems.isEmpty()) {
            Result.success(declared + referenced)
        } else {
            Result.failure(IllegalArgumentException("Mini-app no compatible: " + problems.joinToString("; ")))
        }
    }

    /**
     * Valida las suscripciones `events:` en la instalación (las mini-apps no
     * pasan por el validador de build: el manager es su única puerta).
     *
     * Comprueba pantalla capaz, referencia válida contra los eventos reales
     * del anfitrión (`PluginRegistry.registeredEvents()`), `throttleMs` en
     * rango, muestreo obligatorio en streams continuos y `onEvent` no vacío.
     * Devuelve un error con **todos** los problemas (no solo el primero).
     */
    fun verifyEvents(
        screens: Map<String, MiniAppScreen>,
        availableEvents: Set<String>,
    ): Result<Unit> {
        val problems = mutableListOf<String>()
        screens.forEach { (screenId, screen) ->
            if (screen.events.isEmpty()) return@forEach
            if (screen.type !in eventCapableTypes) {
                problems += "pantalla '$screenId': los eventos solo se soportan en detail/form/wizard"
                return@forEach
            }
            screen.events.forEachIndexed { index, subscription ->
                val where = "pantalla '$screenId', events[$index]"
                val plugin = subscription.plugin?.trim().orEmpty()
                val event = subscription.event?.trim().orEmpty()
                if (plugin.isEmpty() || event.isEmpty()) {
                    problems += "$where: la suscripción necesita 'plugin' y 'event'"
                    return@forEachIndexed
                }
                val ref = "$plugin.$event"
                if (ref !in availableEvents) {
                    problems += "$where: evento desconocido '$ref'"
                    return@forEachIndexed
                }
                val throttle = subscription.throttleMs?.trim()?.toLongOrNull()
                if (subscription.throttleMs != null && (throttle == null || throttle !in throttleRange)) {
                    problems += "$where: 'throttleMs' debe ser 0..60000 (milisegundos)"
                } else if (ref in throttledEvents && (throttle == null || throttle < 100L)) {
                    problems += "$where: el evento '$ref' exige 'throttleMs' de al menos 100"
                }
                if (subscription.onEvent.isEmpty()) {
                    problems += "$where: 'onEvent' no puede estar vacío"
                }
            }
        }

        return if (problems.isEmpty()) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Eventos no válidos: " + problems.joinToString("; ")))
        }
    }

    /**
     * Valida los botones `requestPermission` en la instalación.
     *
     * Comprueba pantalla capaz, permiso resoluble y solicitable, cobertura
     * en el manifiesto del anfitrión (sin declaración el diálogo nunca
     * aparecería) y que no haya peticiones anidadas dentro de cadenas (el
     * diálogo solo existe como botón: el ejecutor no tiene launcher).
     * Devuelve un error con **todos** los problemas.
     *
     * @param availablePermissions manifiestos que el anfitrión declara
     *   (leídos de su propio PackageManager: exactamente lo que el sistema
     *   aceptará dialogar).
     */
    fun verifyPermissions(
        screens: Map<String, MiniAppScreen>,
        availablePermissions: Set<String>,
    ): Result<Unit> {
        val problems = mutableListOf<String>()
        screens.forEach { (screenId, screen) ->
            val requests = screen.actions.filter { it.type == MiniAppActionType.REQUEST_PERMISSION }
            if (requests.isEmpty()) return@forEach
            if (screen.type !in permissionCapableTypes) {
                problems += "pantalla '$screenId': requestPermission solo se soporta en list/detail/form/wizard"
                return@forEach
            }
            requests.forEach { action ->
                val where = "pantalla '$screenId', acción '${action.label ?: action.permission}'"
                val entry = MiniAppPermissions.resolve(action.permission)
                if (entry == null) {
                    problems += "$where: permiso desconocido '${action.permission}' " +
                        "(solicitables: ${MiniAppPermissions.manifests().joinToString(", ")})"
                    return@forEach
                }
                if (entry.manifest !in availablePermissions) {
                    problems += "$where: el anfitrión no declara '${entry.manifest}' " +
                        "(el diálogo nunca aparecería; reconstruye la app con el use:/plugin que lo aporte)"
                    return@forEach
                }
                if (action.onSuccess.any(::containsPermissionRequest) ||
                    action.onError.orEmpty().any(::containsPermissionRequest)
                ) {
                    problems += "$where: requestPermission no se puede anidar dentro de cadenas (solo como botón)"
                }
            }
        }

        return if (problems.isEmpty()) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Permisos no válidos: " + problems.joinToString("; ")))
        }
    }

    private fun containsPermissionRequest(action: MiniAppAction): Boolean =
        action.type == MiniAppActionType.REQUEST_PERMISSION ||
            action.onSuccess.any(::containsPermissionRequest) ||
            action.onError.orEmpty().any(::containsPermissionRequest) ||
            action.thenActions.orEmpty().any(::containsPermissionRequest) ||
            action.elseActions.orEmpty().any(::containsPermissionRequest)

    /**
     * Valida los botones `showChoose` en la instalación (mismo vocabulario
     * que app.yaml: `message` + exactamente dos `options`).
     *
     * Comprueba pantalla capaz, `message` presente, exactamente dos opciones
     * no vacías y que no haya elecciones anidadas dentro de cadenas (un
     * diálogo necesita composición: solo existe como botón). Devuelve un
     * error con **todos** los problemas.
     */
    fun verifyChoose(screens: Map<String, MiniAppScreen>): Result<Unit> {
        val problems = mutableListOf<String>()
        screens.forEach { (screenId, screen) ->
            val chooses = screen.actions.filter { it.type == MiniAppActionType.SHOW_CHOOSE }
            if (chooses.isEmpty()) return@forEach
            if (screen.type !in chooseCapableTypes) {
                problems += "pantalla '$screenId': showChoose solo se soporta en list/detail/form/wizard"
                return@forEach
            }
            chooses.forEach { action ->
                val where = "pantalla '$screenId', acción '${action.label ?: "showChoose"}'"
                if (action.message.isNullOrBlank()) {
                    problems += "$where: showChoose necesita 'message'"
                }
                val options = action.options.filter { it.isNotBlank() }
                if (options.size != 2) {
                    problems += "$where: showChoose necesita exactamente dos 'options' no vacías"
                }
                if (action.thenActions.orEmpty().any(::containsChoose) ||
                    action.elseActions.orEmpty().any(::containsChoose)
                ) {
                    problems += "$where: showChoose no se puede anidar dentro de cadenas (solo como botón)"
                }
            }
        }

        return if (problems.isEmpty()) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Diálogos de elección no válidos: " + problems.joinToString("; ")))
        }
    }

    private fun containsChoose(action: MiniAppAction): Boolean =
        action.type == MiniAppActionType.SHOW_CHOOSE ||
            action.onSuccess.any(::containsChoose) ||
            action.onError.orEmpty().any(::containsChoose) ||
            action.thenActions.orEmpty().any(::containsChoose) ||
            action.elseActions.orEmpty().any(::containsChoose)

    /**
     * Valida los componentes embebidos `fields:` en la instalación.
     *
     * Comprueba pantalla capaz, referencia válida contra los componentes
     * reales del anfitrión (id → props), prop `field` obligatoria y props
     * conocidas. Devuelve un error con **todos** los problemas.
     */
    fun verifyComponents(
        screens: Map<String, MiniAppScreen>,
        availableComponents: Map<String, List<String>>,
    ): Result<Unit> {
        val problems = mutableListOf<String>()
        screens.forEach { (screenId, screen) ->
            val components = screen.fieldComponents
            if (components.isEmpty()) return@forEach
            if (screen.type !in componentCapableTypes) {
                problems += "pantalla '$screenId': los componentes solo se soportan en detail/form"
                return@forEach
            }
            components.forEach { ref ->
                val plugin = ref.plugin?.trim().orEmpty()
                val component = ref.component?.trim().orEmpty()
                if (plugin.isEmpty() || component.isEmpty()) {
                    problems += "pantalla '$screenId': el componente necesita 'plugin' y 'component'"
                    return@forEach
                }
                val fullId = "$plugin/$component"
                val allowed = availableComponents[fullId]
                if (allowed == null) {
                    problems += "pantalla '$screenId': componente desconocido '$fullId'"
                    return@forEach
                }
                val field = ref.props["field"]?.trim().orEmpty()
                if (field.isEmpty()) {
                    problems += "pantalla '$screenId': el componente '$fullId' necesita la prop 'field'"
                }
                val unknown = ref.props.keys - allowed.toSet() - "field"
                if (unknown.isNotEmpty()) {
                    problems += "pantalla '$screenId': el componente '$fullId' no entiende las props: ${unknown.sorted().joinToString(", ")}"
                }
            }
        }

        return if (problems.isEmpty()) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Componentes no válidos: " + problems.joinToString("; ")))
        }
    }
}
