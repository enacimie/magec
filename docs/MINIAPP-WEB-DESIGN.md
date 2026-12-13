# Design: MiniAppWeb

## Overview

The MiniAppWeb manages web screens for mini-apps. It provides an embedded WebView for showing web content inside mini-apps.

## Responsibilities

1. **Render** screens web defined in YAML
2. **Load** content web
3. **Manage** navigation web
4. **Handle** loads errors

## Architecture

```
MiniAppWeb
├── WebRenderer (renderer screens web)
├── WebViewManager (WebView manager)
├── NavigationManager (navigation manager)
└── ErrorHandler (error handler)
```

## screen Flow web

```
1. MiniAppWeb.render(screen)
   └── WebRenderer.render(screen)
       └── Load URL
       └── Show WebView
       └── Return WebView
   
2. MiniAppWeb.navigate(url)
   └── NavigationManager.navigate(url)
       └── Load new URL
       └── Update history
   
3. MiniAppWeb.goBack()
   └── NavigationManager.goBack()
       └── Go back in history
       └── Return Boolean
```

## Components

### MiniAppWeb

```kotlin
class MiniAppWeb(
    private val renderer: WebRenderer,
    private val manager: WebViewManager,
    private val navigation: NavigationManager,
    private val errorHandler: ErrorHandler
) {
    /**
     * Renders a screen web.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Navega to an URL.
     */
    fun navigate(url: String) {
        navigation.navigate(url)
    }
    
    /**
     * Goes back in the history.
     */
    fun goBack(): Boolean {
        return navigation.goBack()
    }
    
    /**
     * Checks if it can go back.
     */
    fun canGoBack(): Boolean {
        return navigation.canGoBack()
    }
    
    /**
     * Recarga the page.
     */
    fun reload() {
        manager.reload()
    }
}
```

### WebRenderer

```kotlin
class WebRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        val url = screen.url ?: return
        
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                        }
                        
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onPageReceivedError(view, request, error)
                        }
                    }
                    
                    loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
```

### WebViewManager

```kotlin
class WebViewManager {
    private var webView: WebView? = null
    
    fun setWebView(webView: WebView) {
        this.webView = webView
    }
    
    fun reload() {
        webView?.reload()
    }
    
    fun goBack() {
        webView?.goBack()
    }
    
    fun canGoBack(): Boolean {
        return webView?.canGoBack() ?: false
    }
    
    fun loadUrl(url: String) {
        webView?.loadUrl(url)
    }
}
```

### NavigationManager

```kotlin
class NavigationManager(
    private val webViewManager: WebViewManager
) {
    private val history = mutableListOf<String>()
    
    fun navigate(url: String) {
        history.add(url)
        webViewManager.loadUrl(url)
    }
    
    fun goBack(): Boolean {
        if (history.size > 1) {
            history.removeAt(history.size - 1)
            val previousUrl = history.last()
            webViewManager.loadUrl(previousUrl)
            return true
        }
        return false
    }
    
    fun canGoBack(): Boolean {
        return history.size > 1
    }
}
```

### ErrorHandler

```kotlin
class ErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("network") -> "Network error. Please check your connection."
            error.contains("not_found") -> "Page not found."
            error.contains("timeout") -> "Request timed out. Please try again."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## UI integration

```kotlin
@Composable
fun WebScreen(
    viewModel: WebViewModel = koinViewModel()
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    
    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            LoadingScreen()
        } else if (error != null) {
            ErrorScreen(error = error!!)
        } else {
            MiniAppWeb.Render(screen)
        }
    }
}
```

## Error handling

```kotlin
sealed class WebException(message: String) : Exception(message) {
    class LoadFailed(message: String) : WebException(message)
    class NavigationFailed(message: String) : WebException(message)
    class NetworkError(message: String) : WebException(message)
}
```

## Performance

### Objetivos

- **Loads:** < 3s
- **Navigation:** < 100ms
- **Retroceso:** < 50ms

### Optimizations

1. **pages cache** - WebView cache
2. **Loads progresiva** - show content while loads
3. **Error handling** - automatic retries

## Security

1. **HTTPS** - only conexiones safe
2. **URL validation** - only URLs permitidas
3. **Sandbox** - restringir acceso to sistema recursos
4. **CSP** — Content Security Policy

## Next steps

1. Implement `MiniAppWeb`
2. Implement `WebRenderer`
3. Implement `WebViewManager`
4. Implement `NavigationManager`
5. Implement `ErrorHandler`
6. Tests unitarios
