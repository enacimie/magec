package com.simploid.dsl.model

import kotlinx.serialization.Serializable

@Serializable
data class AppSpec(
    val schema: String = "1.0",
    val app: AppInfo,
    val theme: Theme? = null,
    val use: List<String> = emptyList(),
    val auth: AuthConfig? = null,
    val data: DataConfig? = null,
    val secrets: List<String> = emptyList(),
    val entities: Map<String, Entity> = emptyMap(),
    val screens: Map<String, Screen> = emptyMap(),
    val navigation: Navigation? = null,
    val rules: Map<String, String> = emptyMap(),
    val plugins: List<PluginRef> = emptyList(),
    val settings: Map<String, Setting> = emptyMap(),
)

@Serializable
data class AppInfo(
    val name: String,
    val id: String,
    val version: String,
    val versionCode: Int,
    val minSdk: Int = 26,
    val targetSdk: String = "latest",
    val description: String? = null,
    val category: String? = null,
) {
    val targetSdkInt: Int get() = targetSdk.toIntOrNull() ?: 35
}