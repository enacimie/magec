# Diseño: MiniAppWebView

## Visión general

El MiniAppWebView es el componente que gestiona los WebViews de las mini-apps. Proporciona renderizado de contenido web con inyección de JavaScript y manejo de eventos.

## Responsabilidades

1. **Renderizar** WebViews definidos en YAML
2. **Inyectar** JavaScript en la página
3. **Gestionar** eventos de WebView
4. **Manejar** errores de carga

## Arquitectura

```
MiniAppWebView
├── WebViewRenderer (renderizador de WebViews)
├── JavaScriptInjector (inyector de JavaScript)
├── WebViewEventHandler (manejador de eventos)
└── WebViewErrorHandler (manejador de errores)
```

## Flujo de WebView

```
1. MiniAppWebView.render(url, config)
   └── WebViewRenderer.render(url, config)
       └── Cargar URL
       └── Inyectar JavaScript
       └── Configurar eventos
       └── Retornar WebView
   
2. MiniAppWebView.injectJavaScript(script)
   └── JavaScriptInjector.inject(script)
       └── Inyectar script
       └── Ejecutar en la página
       └── Retornar resultado
   
3. MiniAppWebView.executeScript(script)
   └── JavaScriptInjector.execute(script)
       └── Ejecutar script
       └── Retornar resultado
```

## Componentes

### MiniAppWebView

```kotlin
class MiniAppWebView(
    private val renderer: WebViewRenderer,
    private val injector: JavaScriptInjector,
    private val eventHandler: WebViewEventHandler,
    private val errorHandler: WebViewErrorHandler
) {
    /**
     * Renderiza un WebView.
     */
    @Composable
    fun Render(url: String, config: WebViewConfig? = null) {
        renderer.Render(url, config)
    }
    
    /**
     * Inyecta JavaScript en la página.
     */
    fun injectJavaScript(script: String) {
        injector.inject(script)
    }
    
    /**
     * Ejecuta un script en la página.
     */
    suspend fun executeScript(script: String): String? {
        return injector.execute(script)
    }
    
    /**
     * Obtiene la URL actual.
     */
    fun getCurrentUrl(): String? {
        return eventHandler.getCurrentUrl()
    }
    
    /**
     * Verifica si puede retroceder.
     */
    fun canGoBack(): Boolean {
        return eventHandler.canGoBack()
    }
    
    /**
     * Retrocede en el historial.
     */
    fun goBack() {
        eventHandler.goBack()
    }
    
    /**
     * Maneja un error de WebView.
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
        // Ejecutar script y retornar resultado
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
        // Manejar inicio de página
    }
    
    fun onPageFinished(url: String) {
        // Manejar fin de página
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

## Integración con UI

```kotlin
@Composable
fun WebViewScreen(
    viewModel: WebViewViewModel = koinViewModel()
) {
    val url by viewModel.url.collectAsState()
    
    MiniAppWebView.Render(url)
}
```

## Manejo de errores

```kotlin
sealed class WebViewException(message: String) : Exception(message) {
    class LoadFailed(message: String) : WebViewException(message)
    class ScriptFailed(message: String) : WebViewException(message)
    class NetworkError(message: String) : WebViewException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 500ms
- **Carga:** < 3s
- **Ejecución de script:** < 100ms

### Optimizaciones

1. **Caché de página** — caché del WebView
2. **Carga progresiva** — mostrar contenido mientras carga
3. **Ejecución eficiente** — scripts optimizados

## Seguridad

1. **HTTPS** — solo conexiones seguras
2. **Validación de URL** — solo URLs permitidas
3. **Sandbox** — restringir acceso a recursos del sistema
4. **CSP** — Content Security Policy

## Próximos pasos

1. Implementar `MiniAppWebView`
2. Implementar `WebViewRenderer`
3. Implementar `JavaScriptInjector`
4. Implementar `WebViewEventHandler`
5. Implementar `WebViewErrorHandler`
6. Tests unitarios
