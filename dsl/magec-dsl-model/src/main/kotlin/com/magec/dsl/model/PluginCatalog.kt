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

    /**
     * Proveedor de ficheros privado de la app. Lo necesitan el plugin
     * `file-storage` y los campos `file` de formulario (T27: abrir desde el
     * detail con `ACTION_VIEW`), así que el pipeline lo emite cuando algo de
     * eso está presente. Las rutas expuestas (`magec_files/` del plugin,
     * `magec_form_media/` de `FormMedia`) se generan en `magec_file_paths.xml`.
     */
    val FILE_PROVIDER_XML = """
        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${'$'}{applicationId}.magec.files"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/magec_file_paths" />
        </provider>
    """.trimIndent()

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
        /** Eventos en streaming que expone (`plugin.evento`, F3). */
        val events: List<String> = emptyList(),
        /** Ids de pantalla que expone (`type: plugin` + `screen: <id>`). */
        val screens: List<String> = emptyList(),
        /** Componentes embebibles que expone (`fields:` con `component:`, F4). */
        val components: List<ComponentEntry> = emptyList(),
        /** Permisos Android que la app debe declarar si usa este plugin. */
        val permissions: List<String> = emptyList(),
        /**
         * Claves de `config:` sin las que el plugin no puede funcionar.
         * Declararlo sin ellas es error de build (no éxito falso en runtime).
         */
        val requiredConfig: List<String> = emptyList(),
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
            actions = listOf("track", "screenView", "clear"),
            screens = listOf("dashboard")),
        Entry("file-storage", "magec-plugin-file-storage", "plugins/magec-plugin-file-storage", "file_storage", "FileStoragePlugin", Kind.CODE_PLUGIN,
            actions = listOf("upload", "download", "delete", "list"),
            screens = listOf("picker"),
            manifestXml = FILE_PROVIDER_XML),
        Entry("i18n", "magec-plugin-i18n", "plugins/magec-plugin-i18n", "i18n", "I18nPlugin", Kind.CODE_PLUGIN,
            actions = listOf("setLanguage", "getLanguage", "languages"),
            screens = listOf("settings"),
            requiredConfig = listOf("languages")),
        Entry("maps", "magec-plugin-maps", "plugins/magec-plugin-maps", "maps", "MapsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("search", "directions", "open")),
        Entry("payments", "magec-plugin-payments", "plugins/magec-plugin-payments", "payments", "PaymentsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("checkout"),
            screens = listOf("checkout"),
            requiredConfig = listOf("checkoutUrl")),
        Entry("theme", "magec-plugin-theme", "plugins/magec-plugin-theme", "theme", "ThemePlugin", Kind.CODE_PLUGIN,
            actions = listOf("set", "get"),
            screens = listOf("settings")),

        // ─── Port de Puntal (Fase A/C) ───────────────────────────────────────
        Entry("keyvalue", "magec-plugin-keyvalue", "plugins/magec-plugin-keyvalue", "keyvalue", "KeyValuePlugin", Kind.CODE_PLUGIN,
            actions = listOf("get", "set", "remove", "clearAll"),
            screens = listOf("store")),
        Entry("tts", "magec-plugin-tts", "plugins/magec-plugin-tts", "tts", "TtsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("speak", "stop"),
            screens = listOf("speak"),
            events = listOf("done", "beforeSpeaking")),
        Entry("sensors", "magec-plugin-sensors", "plugins/magec-plugin-sensors", "sensors", "SensorsPlugin", Kind.CODE_PLUGIN,
            actions = listOf("start", "stop", "read"),
            screens = listOf("live"),
            events = listOf("motion", "shake"),
            permissions = listOf("android.permission.ACTIVITY_RECOGNITION")),
        Entry("canvas", "magec-plugin-canvas", "plugins/magec-plugin-canvas", "canvas", "CanvasPlugin", Kind.CODE_PLUGIN,
            actions = listOf("clear", "undo", "setColor", "toBase64"),
            screens = listOf("draw")),
        Entry("http", "magec-plugin-http", "plugins/magec-plugin-http", "http", "HttpPlugin", Kind.CODE_PLUGIN,
            actions = listOf("get", "post"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("openai", "magec-plugin-openai", "plugins/magec-plugin-openai", "openai", "OpenAiPlugin", Kind.CODE_PLUGIN,
            actions = listOf("converse", "reset", "transcribe", "speak", "generateImage", "generateVideo"),
            screens = listOf("chat"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("speech", "magec-plugin-speech", "plugins/magec-plugin-speech", "speech", "SpeechPlugin", Kind.CODE_PLUGIN,
            actions = listOf("listen", "isAvailable"),
            screens = listOf("listen"),
            permissions = listOf("android.permission.RECORD_AUDIO")),
        Entry("sound", "magec-plugin-sound", "plugins/magec-plugin-sound", "sound", "SoundPlugin", Kind.CODE_PLUGIN,
            actions = listOf("tone", "play", "stop", "vibrate", "monitor", "stopMonitor"),
            screens = listOf("pad"),
            events = listOf("level"),
            permissions = listOf("android.permission.VIBRATE", "android.permission.RECORD_AUDIO")),
        Entry("camera", "magec-plugin-camera", "plugins/magec-plugin-camera", "camera", "CameraPlugin", Kind.CODE_PLUGIN,
            actions = listOf("toBase64", "info"),
            // Sin permiso CAMERA en manifiesto: la captura usa la app de
            // cámara del sistema vía ACTION_IMAGE_CAPTURE (P9); declarar
            // permiso sin consumidor sería puro ruido de permisos.
            screens = listOf("capture")),
        Entry("media", "magec-plugin-media", "plugins/magec-plugin-media", "media", "MediaPlugin", Kind.CODE_PLUGIN,
            actions = listOf("play", "pause", "resume", "stop", "seek", "state"),
            screens = listOf("player"),
            events = listOf("completed"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("translate", "magec-plugin-translate", "plugins/magec-plugin-translate", "translate", "TranslatePlugin", Kind.CODE_PLUGIN,
            actions = listOf("text", "model", "languages"),
            permissions = listOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")),
        Entry("text", "magec-plugin-text", "plugins/magec-plugin-text", "text", "TextPlugin", Kind.CODE_PLUGIN,
            actions = listOf(
                "trim", "upper", "lower",
                "after", "before", "afterLast", "beforeLast",
                "replace", "replaceRegex", "substring", "length",
                "contains", "startsWith", "endsWith", "matches", "isBlank",
                "orDefault", "urlEncode", "urlDecode", "extract",
            )),
        Entry("webview-plus", "magec-plugin-webview-plus", "plugins/magec-plugin-webview-plus", "webviewplus", "WebViewPlusPlugin", Kind.CODE_PLUGIN,
            actions = listOf("load", "evalJs", "goBack", "blockHosts"),
            screens = listOf("browser"),
            events = listOf("webViewString"),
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

                Entry("palette", "magec-plugin-palette", "plugins/magec-plugin-palette", "palette", "PalettePlugin", Kind.CODE_PLUGIN,
            components = listOf(ComponentEntry("swatches", props = listOf("field", "colors", "columns", "selected")))),

        // ─── Generic 2D engine (Puntal mini-games) ──────────────────────────
        Entry("arcade", "magec-plugin-arcade", "plugins/magec-plugin-arcade", "arcade", "ArcadePlugin", Kind.CODE_PLUGIN,
            actions = listOf("spawn", "move", "setVelocity", "remove", "reset", "loadLayout", "deal", "flip"),
            screens = listOf("arena"),
            events = listOf("tick", "touch", "collide", "goal", "match", "mismatch", "win")),

        // ─── Periodic tick source (Clock.Timer equivalent) ──────────────────
        Entry("timer", "magec-plugin-timer", "plugins/magec-plugin-timer", "timer", "TimerPlugin", Kind.CODE_PLUGIN,
            events = listOf("tick")),

Entry("miniapps", "magec-miniapp-android", "magec-miniapp-android", "miniapp", null, Kind.CAPABILITY),
    )

    private val byId: Map<String, Entry> = entries.associateBy { it.id }

    /**
     * Plugins anunciados pero **sin implementación real todavía**: requieren
     * un servicio externo (FCM, OAuth, backend de chat/sync). Declararlos es
     * error de build con el motivo; nunca un éxito falso en runtime.
     */
    val unavailable: Map<String, String> = mapOf(
        "push" to "requiere Firebase Cloud Messaging (google-services.json y dependencias de Firebase)",
        "social-auth" to "requiere credenciales OAuth de un proveedor (Google, Facebook…)",
        "chat" to "requiere un backend de chat con contrato definido",
        "sync" to "requiere un backend de sincronización con contrato definido",
    )

    fun find(id: String): Entry? = byId[id]

    fun require(id: String): Entry = byId[id]
        ?: error("Unknown plugin id '$id' — not in the Magec plugin catalog")

    val ids: List<String> get() = entries.map { it.id }

    /** Módulo del runtime core, siempre presente en cada app generada. */
    const val CORE_MODULE: String = "magec-runtime-android"

    /**
     * Versión de todos los plugins de fábrica (viajan con la plataforma).
     * `plugins[].version` se valida contra ella: declarar otra es error.
     */
    const val PLUGIN_VERSION: String = "1.0.0"

    /** Ids completos de componentes ("plugin/componente"). */
    fun componentIds(): Set<String> =
        entries.flatMap { entry -> entry.components.map { "${entry.id}/${it.id}" } }.toSet()

    /** Entrada del componente "plugin/componente", o null si no existe. */
    fun findComponent(fullId: String): Pair<Entry, ComponentEntry>? {
        val (pluginId, componentId) = fullId.split("/", limit = 2).let {
            if (it.size != 2) return null
            it[0] to it[1]
        }
        val entry = byId[pluginId] ?: return null
        val component = entry.components.firstOrNull { it.id == componentId } ?: return null
        return entry to component
    }
}

/**
 * Componente embebible de un plugin de fábrica (F4).
 *
 * @param id nombre corto dentro del plugin (`"swatches"` en `palette`).
 * @param props claves de props que entiende, incluyendo `"field"` (campo del
 *   formulario donde escribe su valor) cuando es un componente de entrada.
 */
data class ComponentEntry(
    val id: String,
    val props: List<String> = emptyList(),
)
