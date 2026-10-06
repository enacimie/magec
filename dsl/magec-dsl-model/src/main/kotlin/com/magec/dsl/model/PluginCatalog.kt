package com.magec.dsl.model

/**
 * Catálogo de plugins de fábrica y capacidades compilables de la plataforma.
 *
 * Es la única fuente de verdad para resolver `plugins:` de `app.yaml` a
 * código compilable. El codegen lo usa para:
 *
 * - Validar que el id declarado existe (un id desconocido es error, no warning).
 * - Validar pantallas `type: plugin` (plugin declarado + pantalla existente).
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
        /** Acciones que expone (nombre corto, sin prefijo `plugin.`). */
        val actions: List<String> = emptyList(),
        /** Ids de pantalla que expone (`type: plugin` + `screen: <id>`). */
        val screens: List<String> = emptyList(),
        /** Permisos Android que la app debe declarar si usa este plugin. */
        val permissions: List<String> = emptyList(),
        /**
         * XML de componentes de `<application>` que el plugin necesita
         * (receiver, provider…). El pipeline lo emite tal cual en el
         * manifiesto generado: en modo copia los manifiestos de los módulos
         * no se copian, así que el catálogo es la única fuente que funciona
         * en ambos modos.
         */
        val manifestXml: String? = null,
    )

    val entries: List<Entry> = listOf(
        Entry("analytics", "magec-plugin-analytics", "plugins/magec-plugin-analytics", "analytics", "AnalyticsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("track", "screenView"),
            screens = listOf("dashboard")),
        Entry("chat", "magec-plugin-chat", "plugins/magec-plugin-chat", "chat", "ChatPlugin", Kind.CODE_PLUGIN,
            actions = listOf("send", "join", "leave"),
            screens = listOf("list", "room")),
        Entry("file-storage", "magec-plugin-file-storage", "plugins/magec-plugin-file-storage", "file_storage", "FileStoragePlugin", Kind.CODE_PLUGIN,
            actions = listOf("upload", "download", "delete"),
            screens = listOf("picker")),
        Entry("i18n", "magec-plugin-i18n", "plugins/magec-plugin-i18n", "i18n", "I18nPlugin", Kind.CODE_PLUGIN,
            actions = listOf("setLanguage"),
            screens = listOf("settings")),
        Entry("maps", "magec-plugin-maps", "plugins/magec-plugin-maps", "maps", "MapsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("search", "directions"),
            screens = listOf("map", "places")),
        Entry("payments", "magec-plugin-payments", "plugins/magec-plugin-payments", "payments", "PaymentsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("checkout", "refund"),
            screens = listOf("checkout", "history")),
        Entry("push", "magec-plugin-push", "plugins/magec-plugin-push", "push", "PushPlugin", Kind.CODE_PLUGIN,
            actions = listOf("subscribe", "unsubscribe"),
            screens = listOf("settings")),
        Entry("social-auth", "magec-plugin-social-auth", "plugins/magec-plugin-social-auth", "social_auth", "SocialAuthPlugin", Kind.CODE_PLUGIN,
            actions = listOf("login", "logout"),
            screens = listOf("login")),
        Entry("sync", "magec-plugin-sync", "plugins/magec-plugin-sync", "sync", "SyncPlugin", Kind.CODE_PLUGIN,
            actions = listOf("now", "push", "pull"),
            screens = listOf("status")),
        Entry("theme", "magec-plugin-theme", "plugins/magec-plugin-theme", "theme", "ThemePlugin", Kind.CODE_PLUGIN,
            actions = listOf("set"),
            screens = listOf("settings")),

        // ─── Port de Puntal (Fase A/C) ───────────────────────────────────────
        Entry("keyvalue", "magec-plugin-keyvalue", "plugins/magec-plugin-keyvalue", "keyvalue", "KeyValuePlugin", Kind.CODE_PLUGIN,
            actions = listOf("get", "set", "remove", "clearAll"),
            screens = listOf("store")),
        Entry("tts", "magec-plugin-tts", "plugins/magec-plugin-tts", "tts", "TtsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("speak", "stop"),
            screens = listOf("speak")),
        Entry("sensors", "magec-plugin-sensors", "plugins/magec-plugin-sensors", "sensors", "SensorsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("start", "stop", "read"),
            screens = listOf("live"),
            permissions = listOf("android.permission.ACTIVITY_RECOGNITION")),
        Entry("canvas", "magec-plugin-canvas", "plugins/magec-plugin-canvas", "canvas", "CanvasPlugin", Kind.CODE_PLUGIN,
            actions = listOf("clear", "undo", "setColor", "toBase64"),
            screens = listOf("draw")),
        Entry("http", "magec-plugin-http", "plugins/magec-plugin-http", "http", "HttpPlugin", Kind.CODE_PLUGIN,
            actions = listOf("get", "post"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("openai", "magec-plugin-openai", "plugins/magec-plugin-openai", "openai", "OpenAiPlugin", Kind.CODE_PLUGIN,
            actions = listOf("converse", "reset", "transcribe", "speak", "generateImage"),
            screens = listOf("chat"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("speech", "magec-plugin-speech", "plugins/magec-plugin-speech", "speech", "SpeechPlugin", Kind.CODE_PLUGIN,
            actions = listOf("listen", "isAvailable"),
            screens = listOf("listen"),
            permissions = listOf("android.permission.RECORD_AUDIO")),
        Entry("sound", "magec-plugin-sound", "plugins/magec-plugin-sound", "sound", "SoundPlugin", Kind.CODE_PLUGIN,
            actions = listOf("tone", "play", "stop", "vibrate"),
            screens = listOf("pad"),
            permissions = listOf("android.permission.VIBRATE")),
        Entry("camera", "magec-plugin-camera", "plugins/magec-plugin-camera", "camera", "CameraPlugin", Kind.CODE_PLUGIN,
            actions = listOf("toBase64", "info"),
            screens = listOf("capture")),
        Entry("media", "magec-plugin-media", "plugins/magec-plugin-media", "media", "MediaPlugin", Kind.CODE_PLUGIN,
            actions = listOf("play", "pause", "resume", "stop", "seek", "state"),
            screens = listOf("player"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("translate", "magec-plugin-translate", "plugins/magec-plugin-translate", "translate", "TranslatePlugin", Kind.CODE_PLUGIN,
            actions = listOf("text", "model", "languages"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("webview-plus", "magec-plugin-webview-plus", "plugins/magec-plugin-webview-plus", "webviewplus", "WebViewPlusPlugin", Kind.CODE_PLUGIN,
            actions = listOf("load", "evalJs", "goBack", "blockHosts"),
            screens = listOf("browser"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("alarms", "magec-plugin-alarms", "plugins/magec-plugin-alarms", "alarms", "AlarmsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("schedule", "cancel", "cancelAll", "list", "notify"),
            screens = listOf("reminders"),
            permissions = listOf(
                "android.permission.POST_NOTIFICATIONS",
                "android.permission.SCHEDULE_EXACT_ALARM",
                "android.permission.RECEIVE_BOOT_COMPLETED",
            ),
            manifestXml = """
                <receiver
                    android:name="com.magec.runtime.plugins.alarms.AlarmReceiver"
                    android:exported="false">
                    <intent-filter>
                        <action android:name="com.magec.runtime.plugins.alarms.FIRE" />
                    </intent-filter>
                </receiver>
                <receiver
                    android:name="com.magec.runtime.plugins.alarms.BootReceiver"
                    android:exported="false">
                    <intent-filter>
                        <action android:name="android.intent.action.BOOT_COMPLETED" />
                    </intent-filter>
                </receiver>
            """.trimIndent()),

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
