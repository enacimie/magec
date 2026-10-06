package com.magec.runtime.miniapp

/**
 * Permisos Android peligrosos solicitables en runtime por mini-apps (F5).
 *
 * Espejo de `com.magec.dsl.model.KnownPermissions` (el módulo runtime no
 * puede depender del DSL JVM): mismos nombres cortos y mismos manifiestos.
 * Si se añade un permiso solicitable, hay que añadirlo en ambos sitios.
 */
object MiniAppPermissions {

    /** Un permiso solicitable. */
    data class Entry(
        /** Permiso tal cual va en el manifiesto del anfitrión. */
        val manifest: String,
        /** Nombre corto para `permission:`. */
        val shortName: String? = null,
        /** Etiqueta legible para el botón por defecto. */
        val humanName: String,
    )

    private val entries = listOf(
        Entry("android.permission.CAMERA", "camera", "camera"),
        Entry("android.permission.RECORD_AUDIO", "microphone", "microphone"),
        Entry("android.permission.POST_NOTIFICATIONS", "notifications", "notifications"),
        Entry("android.permission.ACCESS_FINE_LOCATION", "location", "location"),
        Entry("android.permission.ACCESS_COARSE_LOCATION", null, "approximate location"),
        Entry("android.permission.ACCESS_BACKGROUND_LOCATION", null, "background location"),
        Entry("android.permission.READ_MEDIA_IMAGES", "storage", "photo library"),
        Entry("android.permission.READ_MEDIA_VIDEO", null, "video library"),
        Entry("android.permission.BLUETOOTH_CONNECT", "bluetooth", "bluetooth"),
        Entry("android.permission.BLUETOOTH_SCAN", null, "bluetooth scan"),
        Entry("android.permission.ACTIVITY_RECOGNITION", "activityRecognition", "physical activity"),
    )

    private val byManifest = entries.associateBy { it.manifest }
    private val byShortName = entries.mapNotNull { entry ->
        entry.shortName?.let { it to entry }
    }.toMap()

    /** Resuelve `permission:` (nombre corto o manifiesto literal) o null. */
    fun resolve(raw: String?): Entry? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return byShortName[trimmed] ?: byManifest[trimmed]
    }

    /** Manifiestos solicitables (para mensajes de error). */
    fun manifests(): List<String> = byManifest.keys.sorted()
}
