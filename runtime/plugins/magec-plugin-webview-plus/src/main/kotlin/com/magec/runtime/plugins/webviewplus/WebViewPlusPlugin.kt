package com.magec.runtime.plugins.webviewplus

import android.content.Context
import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Factory plugin: advanced embedded browser.
 *
 * Extends the DSL's `web` screen with what real apps need
 * (WebGames, Jitsi-style video calls, viewers):
 * - JavaScript, DOM storage, zoom and configurable autoplay.
 * - Fullscreen video (`onShowCustomView`).
 * - File upload from the web (`onShowFileChooser`).
 * - WebRTC: camera/microphone granted to the page if the app has the
 *   permissions (add `use: [camera, microphone]` in app.yaml to request them).
 * - Host blocking (ads/trackers) by domain suffix.
 * - Actions on the open session: `load`, `evalJs`, `goBack`, `blockHosts`.
 *
 * Configuration in app.yaml:
 * ```yaml
 * plugins:
 *   - id: webview-plus
 *     version: "1.0.0"
 *     config: {jsEnabled: "true", blockHosts: "ads.example.com, tracker.example.net"}
 * ```
 *
 * Pantalla: `type: plugin`, `plugin: webview-plus`, `screen: browser`,
 * `params: {url: "https://example.com"}`.
 *
 * The actions require the `browser` screen to be open (there is no
 * browser in the background); when it is not, they return an honest error.
 */
class WebViewPlusPlugin : MagecPlugin {
    override val id = "webview-plus"
    override val version = "1.0.0"
    override val enabledByDefault = true

    /** Contract implemented by the open screen. */
    interface BrowserSession {
        /** False when the screen has no live WebView (nothing to load). */
        fun loadUrl(url: String): Boolean
        suspend fun evaluateJs(script: String): String
        fun goBack(): Boolean
        /** False when the screen has no live WebView (nothing to block). */
        fun setBlockedHosts(hosts: List<String>): Boolean
        val currentUrl: String?
    }

    private var pluginConfig: PluginConfig? = null
    private var config = BrowserConfig()

    @Volatile
    private var activeSession: BrowserSession? = null

    /** `webview-plus.webViewString` payloads waiting to be collected. */
    private val webViewStringEvents = MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 8)

    /**
     * Values pushed by the page through `window.Magec.setWebViewString(...)`
     * (App Inventor's `WebViewStringChange` equivalent), as a flow for the
     * event registry.
     */
    val webViewString: SharedFlow<Map<String, Any?>> = webViewStringEvents.asSharedFlow()

    /** Called from the WebView JS bridge; emits a `webViewString` event. */
    fun onWebViewString(value: String) {
        webViewStringEvents.tryEmit(mapOf("value" to value))
    }

    override fun configure(config: Map<String, String>) {
        this.config = BrowserConfig.from(config)
        this.pluginConfig = PluginConfigImpl(config)
    }

    override fun config(): PluginConfig? = pluginConfig

    /** The screen registers itself on enter and deregisters on exit. */
    fun attachSession(session: BrowserSession) {
        activeSession = session
    }

    fun detachSession(session: BrowserSession) {
        if (activeSession === session) {
            activeSession = null
        }
    }

    override fun register(registry: PluginRegistry) {
        registry.registerAction("webview-plus.load") { input ->
            val url = BrowserSupport.normalizeUrl(
                (input.params["url"] ?: input.params["source"])?.toString()
            )
            when {
                url == null -> ActionResult.Error("webview-plus.load requires 'url'")
                else -> withSession("webview-plus.load") { session ->
                    if (session.loadUrl(url)) {
                        ActionResult.Success(mapOf("url" to url))
                    } else {
                        // Without a WebView there is no navigation: honest error, not a
                        // success that loaded nothing.
                        ActionResult.Error(
                            "webview-plus.load: la pantalla browser está abierta pero sin WebView " +
                                "(ábrala con params {url: …} o navegue antes de cargar)",
                        )
                    }
                }
            }
        }

        registry.registerAction("webview-plus.evalJs") { input ->
            val script = (input.params["script"] ?: input.params["js"])?.toString()?.trim()
            when {
                script.isNullOrEmpty() -> ActionResult.Error("webview-plus.evalJs requires 'script'")
                else -> withSession("webview-plus.evalJs") { session ->
                    runCatching { session.evaluateJs(script) }.fold(
                        onSuccess = { result -> ActionResult.Success(mapOf("result" to result)) },
                        onFailure = { error ->
                            ActionResult.Error(error.message ?: "No se pudo evaluar el script")
                        },
                    )
                }
            }
        }

        registry.registerAction("webview-plus.goBack") {
            withSession("webview-plus.goBack") { session ->
                ActionResult.Success(mapOf("wentBack" to session.goBack()))
            }
        }

        registry.registerAction("webview-plus.blockHosts") { input ->
            val hosts = BrowserSupport.parseHosts(
                (input.params["hosts"] ?: input.params["blockHosts"])?.toString()
            )
            if (hosts.isEmpty()) {
                ActionResult.Error("webview-plus.blockHosts requires 'hosts' (\"a.com, b.com\")")
            } else {
                withSession("webview-plus.blockHosts") { session ->
                    if (session.setBlockedHosts((config.blockedHosts + hosts).distinct())) {
                        ActionResult.Success(mapOf("blocked" to hosts.joinToString(",")))
                    } else {
                        ActionResult.Error("webview-plus.blockHosts: la pantalla browser no tiene WebView vivo")
                    }
                }
            }
        }

        registry.registerEvent("webview-plus.webViewString", webViewString)
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "webview-plus/browser",
            label = "Navegador",
            composableWithParams = { navController: NavController, params: Map<String, String> ->
                BrowserScreen(
                    navController = navController,
                    plugin = this,
                    initialUrl = BrowserSupport.normalizeUrl(params["url"]).orEmpty(),
                    config = config,
                )
            },
        ) { navController: NavController ->
            BrowserScreen(navController, this, "", config)
        },
    )

    /** Runs [block] with the active session or returns the honest error. */
    private inline fun withSession(action: String, block: (BrowserSession) -> ActionResult): ActionResult {
        val session = activeSession
            ?: return ActionResult.Error(
                "$action: no hay ninguna pantalla 'browser' abierta. Abre la pantalla del plugin " +
                    "(type: plugin, screen: browser) antes de usar acciones del navegador."
            )
        return block(session)
    }

    @Suppress("unused")
    private fun context(): Context = org.koin.java.KoinJavaComponent.getKoin().get<Context>()
}
