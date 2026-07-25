package com.simploid.runtime.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant

class TokenStorage(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "simploid_auth",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun saveSession(session: AuthSession) {
        prefs.edit()
            .putString(KEY_TOKEN, session.token)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .putLong(KEY_EXPIRES_AT, session.expiresAt.toEpochMilli())
            .putString(KEY_USER_ID, session.user.id)
            .putString(KEY_USER_EMAIL, session.user.email)
            .putString(KEY_USER_NAME, session.user.displayName)
            .apply()
    }

    fun loadSession(): AuthSession? {
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null) ?: return null
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        val email = prefs.getString(KEY_USER_EMAIL, null)
        val name = prefs.getString(KEY_USER_NAME, null)

        return AuthSession(
            token = token,
            refreshToken = refreshToken,
            expiresAt = Instant.ofEpochMilli(expiresAt),
            user = User(id = userId, email = email, displayName = name),
        )
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    fun isTokenExpired(): Boolean {
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        return Instant.ofEpochMilli(expiresAt).isBefore(Instant.now())
    }

    companion object {
        private const val KEY_TOKEN = "token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_NAME = "user_name"
    }
}

class AuthManager(private val tokenStorage: TokenStorage) {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unknown)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    fun initialize() {
        val session = tokenStorage.loadSession()
        _authState.value = if (session != null) {
            if (tokenStorage.isTokenExpired()) AuthState.Expired
            else AuthState.LoggedIn(session)
        } else {
            AuthState.LoggedOut
        }
    }

    fun onLoginSuccess(session: AuthSession) {
        tokenStorage.saveSession(session)
        _authState.value = AuthState.LoggedIn(session)
    }

    fun onTokenRefreshed(session: AuthSession) {
        tokenStorage.saveSession(session)
        _authState.value = AuthState.LoggedIn(session)
    }

    fun logout() {
        tokenStorage.clear()
        _authState.value = AuthState.LoggedOut
    }

    fun getToken(): String? {
        return tokenStorage.loadSession()?.token
    }
}