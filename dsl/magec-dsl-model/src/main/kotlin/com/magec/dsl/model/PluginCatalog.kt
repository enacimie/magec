package com.magec.dsl.model

/**
 * Catálogo de plugins de fábrica y capacidades compilables de la plataforma.
 *
 * Es la única fuente de verdad para resolver `plugins:` de `app.yaml` a
 * código compilable. El codegen lo usa para:
 *
 * - Validar que el id declarado existe (un id desconocido es error, no warning).
 * - Emitir la dependencia Maven del módulo correcto (modo artefacto).
 * - Copiar solo las fuentes del módulo usado (modo fuentes).
 * - Generar el registro del plugin con su paquete y clase reales.
 *
 * `modulePath` es la ruta del módulo relativa a la raíz `runtime/` del
 * monorepo (o del bundle instalado), y `artifactId` su coordenada publicada.
 *
 * Añadir un plugin de fábrica implica: crear el módulo `magec-plugin-<id>`,
 * añadir su entrada aquí y declararlo en `app.yaml` cuando se quiera usar.
 * Nada más se compila en la app si no está declarado.
 */
object PluginCatalog {

    enum class Kind {
        /** Plugin con clase `MagecPlugin` que se registra en `PluginRegistry`. */
        CODE_PLUGIN,

        /** Capacidad de plataforma sin clase de plugin (p. ej. mini-apps). */
        CAPABILITY,
    }

    data class Entry(
        val id: String,
        val artifactId: String,
        val modulePath: String,
        val packageSegment: String,
        val className: String?,
        val kind: Kind,
    )

    val entries: List<Entry> = listOf(
        Entry("analytics", "magec-plugin-analytics", "plugins/magec-plugin-analytics", "analytics", "AnalyticsPlugin", Kind.CODE_PLUGIN),
        Entry("chat", "magec-plugin-chat", "plugins/magec-plugin-chat", "chat", "ChatPlugin", Kind.CODE_PLUGIN),
        Entry("file-storage", "magec-plugin-file-storage", "plugins/magec-plugin-file-storage", "file_storage", "FileStoragePlugin", Kind.CODE_PLUGIN),
        Entry("i18n", "magec-plugin-i18n", "plugins/magec-plugin-i18n", "i18n", "I18nPlugin", Kind.CODE_PLUGIN),
        Entry("maps", "magec-plugin-maps", "plugins/magec-plugin-maps", "maps", "MapsPlugin", Kind.CODE_PLUGIN),
        Entry("payments", "magec-plugin-payments", "plugins/magec-plugin-payments", "payments", "PaymentsPlugin", Kind.CODE_PLUGIN),
        Entry("push", "magec-plugin-push", "plugins/magec-plugin-push", "push", "PushPlugin", Kind.CODE_PLUGIN),
        Entry("social-auth", "magec-plugin-social-auth", "plugins/magec-plugin-social-auth", "social_auth", "SocialAuthPlugin", Kind.CODE_PLUGIN),
        Entry("sync", "magec-plugin-sync", "plugins/magec-plugin-sync", "sync", "SyncPlugin", Kind.CODE_PLUGIN),
        Entry("theme", "magec-plugin-theme", "plugins/magec-plugin-theme", "theme", "ThemePlugin", Kind.CODE_PLUGIN),
        Entry("miniapps", "magec-miniapp-android", "magec-miniapp-android", "miniapp", null, Kind.CAPABILITY),
    )

    private val byId: Map<String, Entry> = entries.associateBy { it.id }

    fun find(id: String): Entry? = byId[id]

    fun require(id: String): Entry = byId[id]
        ?: error("Unknown plugin id '$id' — not in the Magec plugin catalog")

    val ids: List<String> get() = entries.map { it.id }

    /** Módulo del runtime core, siempre presente en cada app generada. */
    const val CORE_MODULE: String = "magec-runtime-android"
}
