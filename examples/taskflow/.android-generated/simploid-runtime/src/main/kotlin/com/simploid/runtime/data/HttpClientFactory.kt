package com.simploid.runtime.data

import com.simploid.runtime.auth.AuthManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object HttpClientFactory {

    fun create(
        baseUrl: String,
        authManager: AuthManager? = null,
        apiKeyName: String? = null,
        apiKeyValue: String? = null,
        apiKeyIn: String = "header",
        debug: Boolean = false,
    ): HttpClient {
        return HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                    encodeDefaults = true
                    coerceInputValues = true
                })
            }

            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 30_000
            }

            if (debug) {
                install(Logging) {
                    level = LogLevel.BODY
                }
            }

            defaultRequest {
                url(baseUrl)
                contentType(ContentType.Application.Json)

                if (authManager != null) {
                    val token = authManager.getToken()
                    if (token != null) {
                        header("Authorization", "Bearer $token")
                    }
                }

                if (apiKeyName != null && apiKeyValue != null) {
                    when (apiKeyIn) {
                        "header" -> header(apiKeyName, apiKeyValue)
                        "query" -> url { parameters.append(apiKeyName, apiKeyValue) }
                    }
                }
            }
        }
    }
}