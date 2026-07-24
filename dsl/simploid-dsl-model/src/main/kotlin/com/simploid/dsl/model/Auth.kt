package com.simploid.dsl.model

import kotlinx.serialization.Serializable

@Serializable
data class AuthConfig(
    val email: EmailAuth? = null,
    val biometric: BiometricAuth? = null,
)

@Serializable
data class EmailAuth(
    val enabled: Boolean = true,
    val verification: Boolean = true,
)

@Serializable
data class BiometricAuth(
    val enabled: Boolean = true,
)