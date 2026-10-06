package com.magec.runtime.miniapp

import kotlinx.serialization.Serializable

/**
 * Mini-app instalada.
 *
 * Una mini-app es un paquete de pantallas definidas en YAML que se
 * instala desde el store interno. A diferencia de los plugins de fábrica
 * (compilados en el APK), las mini-apps son datos: nunca código.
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
     * Capacidades (plugins del anfitrión) que la mini-app necesita.
     * La instalación se rechaza si el anfitrión no las incluye.
     */
    val uses: List<String> = emptyList(),
)

/**
 * Ruta expuesta por una mini-app instalada.
 *
 * La ruta completa es `<miniAppId>/<screenId>`; el intérprete de mini-apps
 * la convierte en un composable en tiempo de renderizado.
 */
data class MiniAppRoute(
    val route: String,
    val label: String,
    val miniAppId: String,
    val screenId: String,
)
