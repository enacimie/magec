package com.magec.runtime.miniapp

/**
 * Capability verification of a mini-app against the host.
 *
 * Pure (JVM-testable): it receives the set of plugins the app has
 * compiled (`PluginRegistry.registeredIds()`), it does not query them.
 *
 * Dos reglas:
 * 1. Every capability declared in `uses:` must exist in the host.
 * 2. Every `type: plugin` screen, every `call` action and every subscription
 *    `events:` must reference a plugin **also declared in `uses:`**
 *    (no implicit capabilities).
 */
object MiniAppCapabilities {

    /** Screen types with the action runtime (the only ones with events). */
    val eventCapableTypes = setOf(
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Screen types that render embedded components. */
    val componentCapableTypes = setOf(
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Screen types that render `requestPermission` buttons. */
    val permissionCapableTypes = setOf(
        MiniAppScreenType.LIST,
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Screen types that render `showChoose` buttons. */
    val chooseCapableTypes = setOf(
        MiniAppScreenType.LIST,
        MiniAppScreenType.DETAIL,
        MiniAppScreenType.FORM,
        MiniAppScreenType.WIZARD,
    )

    /** Range of `throttleMs` (0 = every event). */
    val throttleRange = 0L..60_000L

    /** `sensors.motion` requires sampling: without it the chain would run at sensor rate. */
    val throttledEvents = setOf("sensors.motion")

    /** Plugins referenced by a mini-app's screens. */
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
     * Verifies `uses` + screen references against the host's plugins
     * host. Returns the effective set of capabilities or an error
     * with **all** the deficiencies (not just the first).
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
     * Validates `events:` subscriptions at installation (mini-apps do
     * not go through the build validator: the manager is their only gate).
     *
     * Checks capable screen, valid reference against the real events
     * of the host (`PluginRegistry.registeredEvents()`), `throttleMs` in
     * range, mandatory sampling on continuous streams and non-empty `onEvent`.
     * Returns an error with **all** the problems (not just the first).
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
     * Validates `requestPermission` buttons at installation.
     *
     * Checks a capable screen, a resolvable and requestable permission, coverage
     * in the host manifest (without a declaration the dialog would never
     * would appear) and that there are no nested requests inside chains (the
     * dialog only exists as a button: the executor has no launcher).
     * Returns an error with **all** the problems.
     *
     * @param availablePermissions manifests the host declares
     *   (read from its own PackageManager: exactly what the system
     *   will accept conversation).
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
     * Validates `showChoose` buttons at installation (same vocabulary
     * as app.yaml: `message` + exactly two `options`).
     *
     * Checks a capable screen, a present `message`, exactly two options
     * non-empty and that there are no nested choices inside chains (a
     * dialog needs composition: it only exists as a button). Returns a
     * error with **all** the problems.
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
     * Validates embedded `fields:` components at installation.
     *
     * Checks capable screen, valid reference against the components
     * the host's real ones (id -> props), mandatory `field` prop and props
     * known ones. Returns an error with **all** the problems.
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
