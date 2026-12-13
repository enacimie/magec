package com.magec.dsl.model

/**
 * Catalog of factory plugins and compilable platform capabilities.
 *
 * It is the single source of truth to resolve `app.yaml`'s `plugins:` into
 * compilable code. The codegen uses it to:
 *
 * - Validate that the declared id exists (an unknown id is an error, not a warning).
 * - Validate `type: plugin` screens (declared plugin + existing screen).
 * - Emit the Maven dependency of the right module (artifact mode).
 * - Copy only the sources of the used module (sources mode).
 * - Generate the plugin registration with its real package and class.
 *
 * `modulePath` is the module path relative to the monorepo's `runtime/` root
 * (or the installed bundle), and `artifactId` its published coordinate.
 *
 * Adding a factory plugin means: create the `magec-plugin-<id>` module,
 * add its entry here and declare it in `app.yaml` when you want to use it.
 * Nothing else is compiled into the app when not declared.
 */
object PluginCatalog {

    /**
     * Private-file provider of the app. The `file-storage` plugin and the
     * form `file` fields need it (T27: open from the detail with
     * `ACTION_VIEW`), so the pipeline emits it when any of this is
     * present. The exposed paths (`magec_files/` of the plugin,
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
        /** Plugin with a `MagecPlugin` class registered in `PluginRegistry`. */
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
        /** Actions it exposes (short name, without the `plugin.` prefix). */
        val actions: List<String> = emptyList(),
        /** Streaming events it exposes (`plugin.event`, F3). */
        val events: List<String> = emptyList(),
        /** Screen ids it exposes (`type: plugin` + `screen: <id>`). */
        val screens: List<String> = emptyList(),
        /** Embeddable components it exposes (`fields:` with `component:`, F4). */
        val components: List<ComponentEntry> = emptyList(),
        /** Android permissions the app must declare when using this plugin. */
        val permissions: List<String> = emptyList(),
        /**
         * `config:` keys without which the plugin cannot work.
         * Declaring it without them is a build error (not false success at runtime).
         */
        val requiredConfig: List<String> = emptyList(),
        /**
         * `<application>` components XML the plugin needs
         * (receivers, providers...). The pipeline emits it as-is in the
         * generated manifest: in copy mode module manifests
         * are not copied, so the catalog is the only source that works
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
            // No CAMERA permission in the manifest: capture uses the system
            // camera app via ACTION_IMAGE_CAPTURE (P9); declaring a
            // permission with no consumer would be pure permission noise.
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
     * Announced plugins but **without real implementation yet**: they require
     * an external service (FCM, OAuth, chat/sync backend). Declaring them is
     * a build error with the reason; never a false success at runtime.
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

    /** Core runtime module, always present in every generated app. */
    const val CORE_MODULE: String = "magec-runtime-android"

    /**
     * Version of all factory plugins (they travel with the platform).
     * `plugins[].version` is validated against it: declaring another is an error.
     */
    const val PLUGIN_VERSION: String = "1.0.0"

    /** Ids completos de componentes ("plugin/componente"). */
    fun componentIds(): Set<String> =
        entries.flatMap { entry -> entry.components.map { "${entry.id}/${it.id}" } }.toSet()

    /** Entry of the "plugin/component", or null when it does not exist. */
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
 * Embeddable component of a factory plugin (F4).
 *
 * @param id short name inside the plugin (`"swatches"` in `palette`).
 * @param props prop keys it understands, including `"field"` (the form field
 *   where it writes its value) when it is an input component.
 */
data class ComponentEntry(
    val id: String,
    val props: List<String> = emptyList(),
)
