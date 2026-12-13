package com.magec.runtime.plugins.http

import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.delay

/**
 * Factory plugin: generic HTTP networking (GET/POST) with JSONPath extraction.
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: http
 *     version: "1.0.0"
 *     config:
 *       baseUrl: "https://api.example.com"
 *       timeoutMs: "30000"
 *       retries: "1"
 * ```
 *
 * Acciones:
 * - `http.get`  → `{url, jsonpath?}`
 * - `http.post` → `{url, body?, jsonpath?}`
 *
 * Resultado (`ActionResult.Success`): `{status, body, value}` donde `value` es
 * the node extracted via `jsonpath` ("" when missing or not requested).
 * Respuestas >= 400 y fallos de red devuelven `ActionResult.Error` legible.
 */
class HttpPlugin : MagecPlugin {
    override val id = "http"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null
    private var httpConfig = HttpConfig()

    private var clientHolder: Lazy<HttpClient> = lazy { createClient() }

    /** Cliente compartido; visible para tests del ciclo de vida. */
    internal val client: HttpClient get() = clientHolder.value

    private fun createClient(): HttpClient =
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = httpConfig.timeoutMs.toLong()
                connectTimeoutMillis = httpConfig.timeoutMs.toLong()
                socketTimeoutMillis = httpConfig.timeoutMs.toLong()
            }
        }

    override fun onTeardown() {
        // Sin uso no hay cliente que cerrar (crearlo para cerrarlo
        // would spin threads for nothing); after closing, the lazy re-arms
        // para que el plugin siga utilizable.
        if (clientHolder.isInitialized()) {
            runCatching { clientHolder.value.close() }
            clientHolder = lazy { createClient() }
        }
    }

    override fun configure(config: Map<String, String>) {
        httpConfig = HttpConfig.from(config)
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        registry.registerAction("http.get") { input ->
            request(
                method = "GET",
                urlParam = input.params["url"] as? String,
                body = null,
                jsonPath = input.params["jsonpath"] as? String,
            )
        }
        registry.registerAction("http.post") { input ->
            request(
                method = "POST",
                urlParam = input.params["url"] as? String,
                body = input.params["body"] as? String,
                jsonPath = input.params["jsonpath"] as? String,
            )
        }
    }

    override fun screens(): List<PluginScreen> = emptyList()

    override fun config(): PluginConfig? = config

    private suspend fun request(
        method: String,
        urlParam: String?,
        body: String?,
        jsonPath: String?,
    ): ActionResult {
        if (urlParam.isNullOrBlank()) {
            return ActionResult.Error("http.${method.lowercase()} requires a 'url' parameter")
        }
        val url = HttpSupport.resolveUrl(httpConfig.baseUrl, urlParam)
        if (!HttpSupport.isSupported(url)) {
            return ActionResult.Error(
                "http.${method.lowercase()}: '$urlParam' is not an http(s) URL " +
                    "(set config.baseUrl or pass an absolute URL)"
            )
        }

        var attempt = 0
        while (true) {
            try {
                val response = when (method) {
                    "POST" -> client.post(url) {
                        contentType(ContentType.Application.Json)
                        setBody(body ?: "")
                    }
                    else -> client.get(url)
                }
                val text = response.bodyAsText()
                if (response.status.value >= 400) {
                    return ActionResult.Error("HTTP ${response.status.value} from $url: ${text.take(200)}")
                }
                val value = jsonPath?.let { path ->
                    runCatching { JsonPath.scalar(JsonPath.extractFromText(text, path)) }
                        .getOrElse { cause ->
                            return ActionResult.Error(cause.message ?: "Invalid jsonpath '$path'")
                        }
                }
                return ActionResult.Success(
                    mapOf(
                        "status" to response.status.value,
                        "body" to text,
                        "value" to (value ?: ""),
                        "url" to url,
                    )
                )
            } catch (e: Exception) {
                if (attempt < httpConfig.retries) {
                    attempt++
                    delay(250L * attempt)
                    continue
                }
                return ActionResult.Error("HTTP request failed for $url: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }
}
