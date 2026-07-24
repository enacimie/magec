package com.simploid.dsl.model

import kotlinx.serialization.Serializable

@Serializable
data class Theme(
    val primary: String,
    val secondary: String,
    val surface: String? = null,
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val font: String = "default",
    val rounding: Rounding = Rounding.MEDIUM,
)

@Serializable
enum class DarkMode {
    @kotlinx.serialization.SerialName("system")
    SYSTEM,
    @kotlinx.serialization.SerialName("always")
    ALWAYS,
    @kotlinx.serialization.SerialName("never")
    NEVER,
}

@Serializable
enum class Rounding {
    @kotlinx.serialization.SerialName("none")
    NONE,
    @kotlinx.serialization.SerialName("small")
    SMALL,
    @kotlinx.serialization.SerialName("medium")
    MEDIUM,
    @kotlinx.serialization.SerialName("large")
    LARGE,
}