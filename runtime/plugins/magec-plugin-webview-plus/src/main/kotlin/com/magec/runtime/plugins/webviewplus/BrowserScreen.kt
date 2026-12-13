@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.webviewplus

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import java.io.ByteArrayInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Sesión de navegación que la pantalla expone al plugin para las acciones
 * (`load`, `evalJs`, `goBack`, `blockHosts`).
 */
private class BrowserSessionState(
    private val initialBlocked: List<String>,
) : WebViewPlusPlugin.BrowserSession {
    var webView: WebView? = null

    /** Hosts bloqueados de la sesión (los lee el interceptor de peticiones). */
    @Volatile
    var blocked: List<String> = initialBlocked

    override fun loadUrl(url: String): Boolean {
        val view = webView ?: return false
        view.post { view.loadUrl(url) }
        return true
    }

    override suspend fun evaluateJs(script: String): String = withContext(Dispatchers.Main) {
        val view = webView ?: throw IllegalStateException("El WebView todavía no está listo")
        suspendCancellableCoroutine { continuation ->
            view.evaluateJavascript(script) { value ->
                if (continuation.isActive) continuation.resume(value ?: "null")
            }
        }
    }

    override fun goBack(): Boolean {
        val view = webView ?: return false
        return if (view.canGoBack()) {
            view.goBack()
            true
        } else {
            false
        }
    }

    override fun setBlockedHosts(hosts: List<String>): Boolean {
        // El interceptor lee `blocked` en cada petición: basta con que el
        // WebView exists (if the screen is absent, there is nothing to block).
        webView ?: return false
        blocked = hosts
        return true
    }

    override val currentUrl: String?
        get() = webView?.url
}

/**
 * Pantalla del plugin webview-plus: navegador real con JS, vídeo a pantalla
 * full, file upload, WebRTC (camera/microphone) and host blocking.
 */
@Composable
fun BrowserScreen(
    navController: NavController,
    plugin: WebViewPlusPlugin,
    initialUrl: String,
    config: BrowserConfig,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val session = remember { BrowserSessionState(config.blockedHosts) }

    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(if (initialUrl.isBlank()) "Falta la URL" else "Cargando…") }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var pendingWebPermission by remember { mutableStateOf<PermissionRequest?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    // Permisos de página (WebRTC): solo se conceden los que la app ya tiene.
    val webResourcePermissions = remember {
        mapOf(
            PermissionRequest.RESOURCE_VIDEO_CAPTURE to Manifest.permission.CAMERA,
            PermissionRequest.RESOURCE_AUDIO_CAPTURE to Manifest.permission.RECORD_AUDIO,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val request = pendingWebPermission
        pendingWebPermission = null
        if (request != null) {
            val allGranted = request.resources.all { resource ->
                val needed = webResourcePermissions[resource]
                needed != null &&
                    ContextCompat.checkSelfPermission(context, needed) == PackageManager.PERMISSION_GRANTED
            }
            if (allGranted) request.grant(request.resources) else request.deny()
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pendingFileCallback?.onReceiveValue(uri?.let { arrayOf(it) })
        pendingFileCallback = null
    }

    // Salir de pantalla completa avisando a la página: sin
    // callback.onCustomViewHidden() el player web cree que sigue en
    // fullscreen and does not let you leave the video.
    fun exitFullscreen() {
        fullscreenView?.let { view -> (view.parent as? ViewGroup)?.removeView(view) }
        fullscreenView = null
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
    }

    DisposableEffect(Unit) {
        plugin.attachSession(session)
        onDispose {
            plugin.detachSession(session)
            exitFullscreen()
            session.webView?.let { webView ->
                // destroy() with the WebView still attached causes the crash
                // conocido de Chromium: desattach + parar antes.
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.stopLoading()
                webView.removeAllViews()
                webView.destroy()
            }
            session.webView = null
        }
    }

    BackHandler {
        if (fullscreenView != null) {
            exitFullscreen()
        } else if (!session.goBack()) {
            navController.popBackStack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Navegador") },
                navigationIcon = {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.semantics { contentDescription = "Volver" },
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (initialUrl.isBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Esta pantalla necesita una URL: añade " +
                            "`params: {url: \"https://…\"}` a la pantalla del plugin en app.yaml.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                return@Scaffold
            }

            if (loading) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Cargando, $progress por ciento" },
                )
            } else {
                LinearProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Carga terminada" },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (session.goBack()) {
                            status = "Atrás"
                        } else {
                            navController.popBackStack()
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Atrás en la página" },
                ) { Text("Atrás") }

                OutlinedButton(
                    onClick = { session.webView?.reload() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Recargar página" },
                ) { Text("Recargar") }
            }

            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = status
                    },
            )

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = config.jsEnabled
                            settings.domStorageEnabled = config.domStorage
                            // JS → native bridge: a page can push a value to
                            // the host via window.Magec.setWebViewString(...)
                            // (App Inventor's WebViewStringChange equivalent).
                            addJavascriptInterface(MagecJsBridge(plugin), "Magec")
                            addJavascriptInterface(MagecJsBridge(plugin), "AppInventor")
                            settings.setSupportZoom(config.zoom)
                            settings.builtInZoomControls = config.zoom
                            settings.displayZoomControls = false
                            settings.mediaPlaybackRequiresUserGesture = !config.autoplay
                            if (config.userAgent.isNotBlank()) {
                                settings.userAgentString = config.userAgent
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean {
                                    val url = request.url.toString()
                                    if (BrowserSupport.isBlocked(url, session.blocked)) return true
                                    if (config.openExternalLinks &&
                                        BrowserSupport.hostOf(url) != BrowserSupport.hostOf(initialUrl)
                                    ) {
                                        runCatching {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                                        }.onFailure { error ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    error.message ?: "No se pudo abrir el enlace externo"
                                                )
                                            }
                                        }
                                        return true
                                    }
                                    return false
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): WebResourceResponse? {
                                    if (BrowserSupport.isBlocked(request.url.toString(), session.blocked)) {
                                        return WebResourceResponse(
                                            "text/plain",
                                            "utf-8",
                                            ByteArrayInputStream(ByteArray(0)),
                                        )
                                    }
                                    return null
                                }

                                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                    loading = true
                                    status = "Cargando ${url.orEmpty()}"
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    loading = false
                                    progress = view.progress
                                    status = "Cargado: ${url.orEmpty()}"
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    error: WebResourceError,
                                ) {
                                    if (request.isForMainFrame) {
                                        loading = false
                                        status = "Error al cargar: ${error.description}"
                                    }
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onPermissionRequest(request: PermissionRequest) {
                                    val unknown = request.resources.any { it !in webResourcePermissions.keys }
                                    val missing = request.resources
                                        .mapNotNull { webResourcePermissions[it] }
                                        .distinct()
                                        .filter {
                                            ContextCompat.checkSelfPermission(context, it) !=
                                                PackageManager.PERMISSION_GRANTED
                                        }
                                    when {
                                        unknown -> request.deny()
                                        missing.isEmpty() -> request.grant(request.resources)
                                        else -> {
                                            pendingWebPermission = request
                                            permissionLauncher.launch(missing.toTypedArray())
                                        }
                                    }
                                }

                                override fun onShowFileChooser(
                                    view: WebView,
                                    filePathCallback: ValueCallback<Array<Uri>>,
                                    fileChooserParams: FileChooserParams,
                                ): Boolean {
                                    pendingFileCallback?.onReceiveValue(null)
                                    pendingFileCallback = filePathCallback
                                    val mime = fileChooserParams.acceptTypes
                                        .firstOrNull { it.isNotBlank() }
                                        ?: "*/*"
                                    fileLauncher.launch(mime)
                                    return true
                                }

                                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                    (view.parent as? ViewGroup)?.removeView(view)
                                    fullscreenView = view
                                    fullscreenCallback = callback
                                }

                                override fun onHideCustomView() {
                                    exitFullscreen()
                                }
                            }

                            session.webView = this
                            loadUrl(initialUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Vídeo a pantalla completa por encima del WebView (que sigue
                // vivo debajo para no perder la sesión).
                fullscreenView?.let { view ->
                    AndroidView(
                        factory = { view },
                        modifier = Modifier.fillMaxSize(),
                        onRelease = { released ->
                            (released.parent as? ViewGroup)?.removeView(released)
                        },
                    )
                }
            }
        }
    }
}

/**
 * JavaScript bridge exposed to loaded pages as `window.Magec` and
 * `window.AppInventor` (the latter for App Inventor compatibility).
 *
 * A page calls `window.Magec.setWebViewString(value)` to push a value to the
 * host, which turns it into a `webview-plus.webViewString` event.
 */
internal class MagecJsBridge(private val plugin: WebViewPlusPlugin) {

    @android.webkit.JavascriptInterface
    fun setWebViewString(value: String) {
        plugin.onWebViewString(value)
    }
}
