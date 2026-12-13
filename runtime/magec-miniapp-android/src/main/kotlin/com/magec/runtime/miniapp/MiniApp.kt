package com.magec.runtime.miniapp

import kotlinx.serialization.Serializable

/**
 * Mini-app instalada.
 *
 * A mini-app is a package of screens defined in YAML that
 * installs from the internal store. Unlike factory plugins
 * (compiled into the APK), mini-apps are data: never code.
 */
@Serializable
data class MiniApp(
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val icon: String? = null,
    val author: String? = null,
    val category: String? = null,
    val tags: List<String> = emptyList(),
    val rating: Float = 0f,
    val size: Long = 0L,
    val minAppVersion: String = "1.0.0",
    val targetAppVersion: String = "1.0.0",
    val isEnabled: Boolean = true,
    val installedAt: Long = 0L,
    /** Routes the mini-app exposes (screen ids, relative). */
    val screens: List<String> = emptyList(),
    /**
     * Capabilities (host plugins) the mini-app needs.
     * The installation is rejected when the host does not include them.
     */
    val uses: List<String> = emptyList(),
)

/**
 * Route exposed by an installed mini-app.
 *
 * The full route is `<miniAppId>/<screenId>`; the mini-app interpreter
 * turns it into a composable at render time.
 */
data class MiniAppRoute(
    val route: String,
    val label: String,
    val miniAppId: String,
    val screenId: String,
)
