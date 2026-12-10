package com.magec.dsl.model

/**
 * Tokens accepted in `use:` — single source of truth for the manifest
 * permissions a declaration adds.
 *
 * Before this, the token→permission mapping lived only inside the CLI's
 * `generateManifest` (hardcoded `if`s) and the JSON schema's `use` enum was
 * maintained by hand, so the two drifted (`microphone` was accepted by the
 * compiler but rejected by the Studio). Keeping it in the model lets the
 * schema, the codegen and the validator share one list.
 */
object UseCatalog {

    data class Entry(val token: String, val permissions: List<String>)

    val entries: List<Entry> = listOf(
        Entry("internet", listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("camera", listOf("android.permission.CAMERA")),
        Entry("microphone", listOf("android.permission.RECORD_AUDIO")),
        Entry("notifications", listOf("android.permission.POST_NOTIFICATIONS")),
        Entry("location", listOf("android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION")),
        Entry("locationBackground", listOf("android.permission.ACCESS_BACKGROUND_LOCATION")),
        // T23: `biometrics` retirado — ningún código genera un BiometricPrompt,
        // así que declarar USE_BIOMETRIC era un permiso huérfano (violación de
        // higiene de manifiesto, igual que CAMERA sin uso en P9). Volverá junto
        // a una puerta biométrica real.
        Entry("storage", listOf("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO")),
        Entry("bluetooth", listOf("android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_SCAN")),
        Entry("alarms", listOf("android.permission.SCHEDULE_EXACT_ALARM")),
    )

    /** Every accepted `use:` token, in declaration order. */
    val tokens: List<String> = entries.map { it.token }

    /** Manifest permissions added by a token (empty for an unknown token). */
    fun permissionsFor(token: String): List<String> =
        entries.firstOrNull { it.token == token }?.permissions.orEmpty()
}
