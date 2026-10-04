# Diseño: MiniAppWeb

## Visión general

El MiniAppWeb es el componente que gestiona las pantallas web de las mini-apps. Proporciona un WebView integrado para mostrar contenido web dentro de las mini-apps.

## Responsabilidades

1. **Renderizar** pantallas web definidas en YAML
2. **Cargar** contenido web
3. **Gestionar** navegación web
4. **Manejar** errores de carga

## Arquitectura

```
MiniAppWeb
├── WebRenderer (renderizador de pantallas web)
├── WebViewManager (gestor de WebView)
├── NavigationManager (gestor de navegación)
└── ErrorHandler (manejador de errores)
```

## Flujo de pantalla web

```
1. MiniAppWeb.render(screen)
   └── WebRenderer.render(screen)
       └── Cargar URL
       └── Mostrar WebView
       └── Retornar WebView
   
2. MiniAppWeb.navigate(url)
   └── NavigationManager.navigate(url)
       └── Cargar nueva URL
       └── Actualizar historial
   
3. MiniAppWeb.goBack()
   └── NavigationManager.goBack()
       └── Retroceder en historial
       └── Retornar Boolean
```

## Componentes

### MiniAppWeb

```kotlin
class MiniAppWeb(
    private val renderer: WebRenderer,
    private val manager: WebViewManager,
    private val navigation: NavigationManager,
    private val errorHandler: ErrorHandler
) {
    /**
     * Renderiza una pantalla web.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Navega a una URL.
     */
    fun navigate(url: String) {
        navigation.navigate(url)
    }
    
    /**
     * Retrocede en el historial.
     */
    fun goBack(): Boolean {
        return navigation.goBack()
    }
    
    /**
     * Verifica si puede retroceder.
     */
    fun canGoBack(): Boolean {
        return navigation.canGoBack()
    }
    
    /**
     * Recarga la página.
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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class WebException(message: String) : Exception(message) {
    class LoadFailed(message: String) : WebException(message)
    class NavigationFailed(message: String) : WebException(message)
    class NetworkError(message: String) : WebException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 3s
- **Navegación:** < 100ms
- **Retroceso:** < 50ms

### Optimizaciones

1. **Caché de páginas** — caché del WebView
2. **Carga progresiva** — mostrar contenido mientras carga
3. **Manejo de errores** — reintentos automáticos

## Seguridad

1. **HTTPS** — solo conexiones seguras
2. **Validación de URL** — solo URLs permitidas
3. **Sandbox** — restringir acceso a recursos del sistema
4. **CSP** — Content Security Policy

## Próximos pasos

1. Implementar `MiniAppWeb`
2. Implementar `WebRenderer`
3. Implementar `WebViewManager`
4. Implementar `NavigationManager`
5. Implementar `ErrorHandler`
6. Tests unitarios
