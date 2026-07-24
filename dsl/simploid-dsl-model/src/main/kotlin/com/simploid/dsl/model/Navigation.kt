package com.simploid.dsl.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Navigation(
    val start: String,
    val type: NavigationType,
    val tabs: List<TabConfig> = emptyList(),
    val routes: Map<String, RouteConfig> = emptyMap(),
)

@Serializable
enum class NavigationType {
    @SerialName("bottomTabs") BOTTOM_TABS,
    @SerialName("drawer") DRAWER,
    @SerialName("rail") RAIL,
    @SerialName("stack") STACK,
}

@Serializable
data class TabConfig(
    val label: String,
    val icon: String,
    val route: String,
)

@Serializable
data class RouteConfig(
    val screen: String,
    val params: Map<String, String> = emptyMap(),
    val deepLinks: List<String> = emptyList(),
)