package com.simploid.dsl.model

import kotlinx.serialization.Serializable

@Serializable
data class DataConfig(
    val backend: Backend = Backend.NONE,
    val baseUrl: String? = null,
    val auth: AuthType = AuthType.NONE,
    val apiKeyName: String? = null,
    val apiKeyIn: ApiKeyLocation = ApiKeyLocation.HEADER,
    val apiKey: String? = null,
    val env: Map<String, EnvConfig> = emptyMap(),
)

@Serializable
enum class Backend {
    @kotlinx.serialization.SerialName("none")
    NONE,
    @kotlinx.serialization.SerialName("rest")
    REST,
}

@Serializable
enum class AuthType {
    @kotlinx.serialization.SerialName("none")
    NONE,
    @kotlinx.serialization.SerialName("bearer")
    BEARER,
    @kotlinx.serialization.SerialName("apiKey")
    API_KEY,
}

@Serializable
enum class ApiKeyLocation {
    @kotlinx.serialization.SerialName("header")
    HEADER,
    @kotlinx.serialization.SerialName("query")
    QUERY,
}

@Serializable
data class EnvConfig(
    val baseUrl: String? = null,
)