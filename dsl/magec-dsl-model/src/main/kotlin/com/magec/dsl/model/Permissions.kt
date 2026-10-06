package com.magec.dsl.model

/**
 * Permisos Android peligrosos solicitables en runtime (F5).
 *
 * Fuente única para `requestPermission` (`permission:` en app.yaml y en
 * mini-apps). Un permiso solo es útil si el sistema puede mostrar el diálogo:
 * por eso solo están los peligrosos (los de tiempo de instalación como
 * INTERNET o VIBRATE se conceden solos y pedirlos sería un no-op
 * silencioso — el validador los rechaza con el motivo).
 *
 * Cada entrada indica los `use:` que lo declaran en el manifiesto (el
 * pipeline solo emite `<uses-permission>` para esos tokens y para los
 * permisos de plugins declarados: sin declaración el diálogo nunca
 * aparecería y el resultado sería denegado siempre).
 */
object KnownPermissions {

    /** Un permiso solicitable con sus tokens `use:` que lo cubren. */
    data class Entry(
        /** Permiso tal cual va en el manifiesto. */
        val manifest: String,
        /** Tokens `use:` que lo declaran (vacío = solo vía plugin). */
        val useTokens: List<String> = emptyList(),
        /** Nombre corto para `permission:` (además del manifiesto literal). */
        val shortName: String? = null,
        /** Etiqueta legible para el botón por defecto. */
        val humanName: String,
    )

    private val entries = listOf(
        Entry(
            manifest = "android.permission.CAMERA",
            useTokens = listOf("camera"),
            shortName = "camera",
            humanName = "camera",
        ),
        Entry(
            manifest = "android.permission.RECORD_AUDIO",
            useTokens = listOf("microphone"),
            shortName = "microphone",
            humanName = "microphone",
        ),
        Entry(
            manifest = "android.permission.POST_NOTIFICATIONS",
            useTokens = listOf("notifications"),
            shortName = "notifications",
            humanName = "notifications",
        ),
        Entry(
            manifest = "android.permission.ACCESS_FINE_LOCATION",
            useTokens = listOf("location"),
            shortName = "location",
            humanName = "location",
        ),
        Entry(
            manifest = "android.permission.ACCESS_COARSE_LOCATION",
            useTokens = listOf("location"),
            humanName = "approximate location",
        ),
        Entry(
            manifest = "android.permission.ACCESS_BACKGROUND_LOCATION",
            useTokens = listOf("locationBackground"),
            humanName = "background location",
        ),
        Entry(
            manifest = "android.permission.READ_MEDIA_IMAGES",
            useTokens = listOf("storage"),
            shortName = "storage",
            humanName = "photo library",
        ),
        Entry(
            manifest = "android.permission.READ_MEDIA_VIDEO",
            useTokens = listOf("storage"),
            humanName = "video library",
        ),
        Entry(
            manifest = "android.permission.BLUETOOTH_CONNECT",
            useTokens = listOf("bluetooth"),
            shortName = "bluetooth",
            humanName = "bluetooth",
        ),
        Entry(
            manifest = "android.permission.BLUETOOTH_SCAN",
            useTokens = listOf("bluetooth"),
            humanName = "bluetooth scan",
        ),
        Entry(
            manifest = "android.permission.ACTIVITY_RECOGNITION",
            shortName = "activityRecognition",
            humanName = "physical activity",
        ),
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

    /** ¿Es un permiso literal con formato de manifiesto? (para el mensaje). */
    fun looksLikeManifest(raw: String?): Boolean =
        raw?.trim()?.startsWith("android.permission.") == true

    /** Nombres cortos aceptados (para sugerencias). */
    fun shortNames(): List<String> = byShortName.keys.sorted()

    /** Manifiestos solicitables (para sugerencias). */
    fun manifests(): List<String> = byManifest.keys.sorted()

    /**
     * Tokens `use:` que cubren un manifiesto, p. ej. `CAMERA` → `[camera]`.
     * Vacío = solo lo cubre declarar un plugin que lo aporte.
     */
    fun coveringUseTokens(manifest: String): List<String> =
        byManifest[manifest]?.useTokens.orEmpty()
}
