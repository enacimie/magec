package com.simploid.dsl.model

import kotlinx.serialization.Serializable

@Serializable
data class Setting(
    val type: SettingType,
    val default: String? = null,
    val label: String? = null,
    val values: List<String>? = null,
    val min: String? = null,
    val max: String? = null,
)

@Serializable
enum class SettingType {
    @kotlinx.serialization.SerialName("text") TEXT,
    @kotlinx.serialization.SerialName("int") INT,
    @kotlinx.serialization.SerialName("decimal") DECIMAL,
    @kotlinx.serialization.SerialName("currency") CURRENCY,
    @kotlinx.serialization.SerialName("boolean") BOOLEAN,
    @kotlinx.serialization.SerialName("date") DATE,
    @kotlinx.serialization.SerialName("time") TIME,
    @kotlinx.serialization.SerialName("email") EMAIL,
    @kotlinx.serialization.SerialName("phone") PHONE,
    @kotlinx.serialization.SerialName("url") URL,
    @kotlinx.serialization.SerialName("enum") ENUM,
}