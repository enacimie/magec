package com.magec.runtime.miniapp

/**
 * Dangerous Android permissions requestable at runtime by mini-apps (F5).
 *
 * Mirror of `com.magec.dsl.model.KnownPermissions` (the runtime module
 * cannot depend on the JVM DSL): same short names and same manifests.
 * If a requestable permission is added, it must be added in both places.
 */
object MiniAppPermissions {

    /** A requestable permission. */
    data class Entry(
        /** The permission as-is goes into the host manifest. */
        val manifest: String,
        /** Short name for `permission:`. */
        val shortName: String? = null,
        /** Readable label for the default button. */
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

    /** Requestable manifests (for error messages). */
    fun manifests(): List<String> = byManifest.keys.sorted()
}
