package com.simploid.dsl.model

import kotlinx.serialization.Serializable

@Serializable
data class Entity(
    val label: String? = null,
    val pluralLabel: String? = null,
    val fields: Map<String, Field> = emptyMap(),
    val permissions: EntityPermissions? = null,
)

@Serializable
data class EntityPermissions(
    val write: PermissionLevel = PermissionLevel.AUTHENTICATED,
    val read: PermissionLevel = PermissionLevel.AUTHENTICATED,
    val delete: PermissionLevel = PermissionLevel.AUTHENTICATED,
)

@Serializable
enum class PermissionLevel {
    @kotlinx.serialization.SerialName("public")
    PUBLIC,
    @kotlinx.serialization.SerialName("authenticated")
    AUTHENTICATED,
    @kotlinx.serialization.SerialName("owner")
    OWNER,
}

@Serializable
data class Field(
    val type: FieldType,
    val required: Boolean? = null,
    val optional: Boolean? = null,
    val label: String? = null,
    val default: String? = null,
    val min: String? = null,
    val max: String? = null,
    val values: List<String>? = null,
    val relationTo: String? = null,
    val computed: String? = null,
)

@Serializable
enum class FieldType {
    @kotlinx.serialization.SerialName("text")
    TEXT,
    @kotlinx.serialization.SerialName("longText")
    LONG_TEXT,
    @kotlinx.serialization.SerialName("int")
    INT,
    @kotlinx.serialization.SerialName("decimal")
    DECIMAL,
    @kotlinx.serialization.SerialName("currency")
    CURRENCY,
    @kotlinx.serialization.SerialName("boolean")
    BOOLEAN,
    @kotlinx.serialization.SerialName("date")
    DATE,
    @kotlinx.serialization.SerialName("datetime")
    DATETIME,
    @kotlinx.serialization.SerialName("time")
    TIME,
    @kotlinx.serialization.SerialName("email")
    EMAIL,
    @kotlinx.serialization.SerialName("phone")
    PHONE,
    @kotlinx.serialization.SerialName("url")
    URL,
    @kotlinx.serialization.SerialName("enum")
    ENUM,
    @kotlinx.serialization.SerialName("image")
    IMAGE,
    @kotlinx.serialization.SerialName("file")
    FILE,
    @kotlinx.serialization.SerialName("relation")
    RELATION,
    @kotlinx.serialization.SerialName("relationList")
    RELATION_LIST,
    @kotlinx.serialization.SerialName("json")
    JSON,
    @kotlinx.serialization.SerialName("password")
    PASSWORD,
    @kotlinx.serialization.SerialName("location")
    LOCATION,
}