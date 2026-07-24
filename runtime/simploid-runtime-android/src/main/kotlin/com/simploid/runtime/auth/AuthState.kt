package com.simploid.runtime.auth

import java.time.Instant

data class User(
    val id: String,
    val email: String? = null,
    val displayName: String? = null,
)

data class AuthSession(
    val token: String,
    val refreshToken: String,
    val expiresAt: Instant,
    val user: User,
)

sealed interface AuthState {
    object Unknown : AuthState
    object LoggedOut : AuthState
    object LoggingIn : AuthState
    data class LoggedIn(val session: AuthSession) : AuthState
    object Expired : AuthState
    object Refreshing : AuthState
}