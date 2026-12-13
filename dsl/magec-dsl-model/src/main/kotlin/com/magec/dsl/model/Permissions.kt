package com.magec.dsl.model

/**
 * Permisos Android peligrosos solicitables en runtime (F5).
 *
 * Single source for `requestPermission` (`permission:` in app.yaml and in
 * mini-apps). A permission is only useful if the system can show the dialog:
 * that is why only the dangerous ones are here (install-time ones like
 * INTERNET or VIBRATE grant themselves and asking would be a silent
 * no-op - the validator rejects them with the reason).
 *
 * Each entry lists the `use:` tokens that declare it in the manifest (the
 * pipeline only emits `<uses-permission>` for those tokens and for the
 * permissions of declared plugins: without the declaration the dialog never
 * would appear and the result would always be denied).
 */
object KnownPermissions {

    /** A requestable permission with the `use:` tokens that cover it. */
    data class Entry(
        /** Permission as it goes in the manifest. */
        val manifest: String,
        /** `use:` tokens that declare it (empty = only via plugin). */
        val useTokens: List<String> = emptyList(),
        /** Short name for `permission:` (besides the literal manifest). */
        val shortName: String? = null,
        /** Readable label for the default button. */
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

    /** Is it a literal manifest-format permission? (for the message). */
    fun looksLikeManifest(raw: String?): Boolean =
        raw?.trim()?.startsWith("android.permission.") == true

    /** Accepted short names (for suggestions). */
    fun shortNames(): List<String> = byShortName.keys.sorted()

    /** Requestable manifests (for suggestions). */
    fun manifests(): List<String> = byManifest.keys.sorted()

    /**
     * `use:` tokens that cover a manifest, e.g. `CAMERA` -> `[camera]`.
     * Empty = only declaring a plugin that provides it covers it.
     */
    fun coveringUseTokens(manifest: String): List<String> =
        byManifest[manifest]?.useTokens.orEmpty()
}
