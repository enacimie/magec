package com.magec.runtime.miniapp

/**
 * Verificación de capacidades de una mini-app contra el anfitrión.
 *
 * Pura (JVM-testable): recibe el conjunto de plugins que la app tiene
 * compilados (`PluginRegistry.registeredIds()`), no los consulta.
 *
 * Dos reglas:
 * 1. Toda capacidad declarada en `uses:` debe existir en el anfitrión.
 * 2. Toda pantalla `type: plugin` debe referenciar un plugin **declarado
 *    también en `uses:`** (nada de capacidades implícitas).
 */
object MiniAppCapabilities {

    /** Plugins referenciados por las pantallas de una mini-app. */
    fun referencedPlugins(screens: Map<String, MiniAppScreen>): Set<String> =
        screens.values
            .mapNotNull { it.plugin?.trim()?.takeIf(String::isNotEmpty) }
            .toSet()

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
}
