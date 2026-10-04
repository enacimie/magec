package com.magec.dsl.model

import kotlinx.serialization.Serializable

@Serializable
data class PluginRef(
    val id: String,
    val version: String,
    val source: PluginSource = PluginSource.AUTO,
    val url: String? = null,
    val ref: String? = null,
    val config: Map<String, String> = emptyMap(),
)

@Serializable
enum class PluginSource {
    @kotlinx.serialization.SerialName("auto")
    AUTO,
    @kotlinx.serialization.SerialName("maven")
    MAVEN,
    @kotlinx.serialization.SerialName("git")
    GIT,
    @kotlinx.serialization.SerialName("local")
    LOCAL,
    @kotlinx.serialization.SerialName("registry")
    REGISTRY,
}