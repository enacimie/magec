# Design: MiniAppWebView

## Overview

The MiniAppWebView component manages mini-app WebViews. It provides web content rendering with JavaScript injection and event handling.

## Responsibilities

1. **Render** WebViews defined in YAML
2. **Inject** JavaScript into the page
3. **Manage** WebView events
4. **Handle** loads errors

## Architecture

```
MiniAppWebView
├── WebViewRenderer (WebView renderer)
├── JavaScriptInjector (JavaScript inyector)
├── WebViewEventHandler (handler events)
└── WebViewErrorHandler (error handler)
```

## WebView Flow

```
1. MiniAppWebView.render(url, config)
   └── WebViewRenderer.render(url, config)
       └── Load URL
       └── Inject JavaScript
       └── Configure events
       └── Return WebView
   
2. MiniAppWebView.injectJavaScript(script)
   └── JavaScriptInjector.inject(script)
       └── Inject script
       └── Run in the page
       └── Return result
   
3. MiniAppWebView.executeScript(script)
   └── JavaScriptInjector.execute(script)
       └── Run script
       └── Return result
```

## Components

### MiniAppWebView

```kotlin
class MiniAppWebView(
    private val renderer: WebViewRenderer,
    private val injector: JavaScriptInjector,
    private val eventHandler: WebViewEventHandler,
    private val errorHandler: WebViewErrorHandler
) {
    /**
     * Renders a WebView.
     */
    @Composable
    fun Render(url: String, config: WebViewConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Injects JavaScript in the page.
     */
    fun injectJavaScript(script: String) {
        injector.inject(script)
    }
    
    /**
     * Runs a script in the page.
     */
    suspend fun executeScript(script: String): String? {
        return injector.execute(script)
    }
    
    /**
     * Returns the URL current.
     */
    fun getCurrentUrl(): String? {
        return eventHandler.getCurrentUrl()
    }
    
    /**
     * Checks if it can go back.
     */
    fun canGoBack(): Boolean {
        return eventHandler.canGoBack()
    }
    
    /**
     * Goes back in the history.
     */
    fun goBack() {
        eventHandler.goBack()
    }
    
    /**
     * Handles a WebView error.
     */
    fun handleError(error: String): String {
        return errorHandler.handle(error)
    }
}

data class WebViewConfig(
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val allowFileAccess: Boolean = false,
    val allowContentAccess: Boolean = false
)
```

### WebViewRenderer

```kotlin
class WebViewRenderer {
    
    @Composable
    fun Render(url: String, config: WebViewConfig?) {
        var isLoading by remember { mutableStateOf(true) }
        var isError by remember { mutableStateOf(false) }
        
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator()
                }
                isError -> {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error loading page",
                        modifier = Modifier.size(48.dp)
                    )
                }
                else -> {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                settings.apply {
                                    javaScriptEnabled = config?.javaScriptEnabled ?: true
                                    domStorageEnabled = config?.domStorageEnabled ?: true
                                    allowFileAccess = config?.allowFileAccess ?: false
                                    allowContentAccess = config?.allowContentAccess ?: false
                                }
                                
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        isLoading = false
                                    }
                                    
                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        isError = true
                                    }
                                }
                                
                                loadUrl(url)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
```

### JavaScriptInjector

```kotlin
class JavaScriptInjector {
    private var webView: WebView? = null
    
    fun setWebView(webView: WebView) {
        this.webView = webView
    }
    
    fun inject(script: String) {
        webView?.evaluateJavascript(script, null)
    }
    
    suspend fun execute(script: String): String? {
        // Run script and return result
        return null
    }
}
```

### WebViewEventHandler

```kotlin
class WebViewEventHandler {
    private var webView: WebView? = null
    
    fun setWebView(webView: WebView) {
        this.webView = webView
    }
    
    fun getCurrentUrl(): String? {
        return webView?.url
    }
    
    fun canGoBack(): Boolean {
        return webView?.canGoBack() ?: false
    }
    
    fun goBack() {
        webView?.goBack()
    }
    
    fun onPageStarted(url: String) {
        // Handle inicio page
    }
    
    fun onPageFinished(url: String) {
        // Handle fin page
    }
}
```

### WebViewErrorHandler

```kotlin
class WebViewErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("network") -> "Network error. Please check your connection."
            error.contains("ssl") -> "SSL error. The connection is not secure."
            error.contains("not_found") -> "Page not found."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## UI integration

```kotlin
@Composable
fun WebViewScreen(
    viewModel: WebViewViewModel = koinViewModel()
) {
    val url by viewModel.url.collectAsState()
    
    MiniAppWebView.Render(url)
}
```

## Error handling

```kotlin
sealed class WebViewException(message: String) : Exception(message) {
    class LoadFailed(message: String) : WebViewException(message)
    class ScriptFailed(message: String) : WebViewException(message)
    class NetworkError(message: String) : WebViewException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 500ms
- **Loads:** < 3s
- **Script execution:** < 100ms

### Optimizations

1. **Cache page** - WebView cache
2. **Loads progresiva** - show content while loads
3. **efficient execution** - scripts optimizados

## Security

1. **HTTPS** - only conexiones safe
2. **URL validation** - only URLs permitidas
3. **Sandbox** - restringir acceso to sistema recursos
4. **CSP** — Content Security Policy

## Next steps

1. Implement `MiniAppWebView`
2. Implement `WebViewRenderer`
3. Implement `JavaScriptInjector`
4. Implement `WebViewEventHandler`
5. Implement `WebViewErrorHandler`
6. Tests unitarios
