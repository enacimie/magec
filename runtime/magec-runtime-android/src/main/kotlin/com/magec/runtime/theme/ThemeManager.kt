package com.magec.runtime.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import org.koin.java.KoinJavaComponent

/** Preferencia de tema claro/oscuro. */
enum class DarkModePreference {
    SYSTEM, ALWAYS, NEVER;

    /** Stable id for app.yaml and actions ("light"/"dark"/"system"). */
    val id: String
        get() = when (this) {
            SYSTEM -> "system"
            ALWAYS -> "dark"
            NEVER -> "light"
        }

    companion object {
        fun parse(value: String?): DarkModePreference? = when (value?.trim()?.lowercase()) {
            "light", "claro", "never" -> NEVER
            "dark", "oscuro", "always" -> ALWAYS
            "system", "sistema", "auto" -> SYSTEM
            else -> null
        }

        fun fromId(id: String): DarkModePreference? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Global theme state.
 *
 * It is a singleton with observable Compose state: the generated theme
 * (`AppTheme`) reads [isDark] so **the whole app recomposes** when
 * the `theme` plugin changes the preference. The user's choice persists in
 * `SharedPreferences`; app.yaml's `defaultTheme` applies only when the
 * user has not chosen yet (and it is not persisted, so editing the YAML
 * siga teniendo efecto).
 */
object ThemeManager {
    private const val PREFS = "magec_theme"
    private const val KEY_MODE = "mode"

    private val _preference = mutableStateOf(DarkModePreference.SYSTEM)

    /** Current preference as Compose state. */
    val preference: State<DarkModePreference> get() = _preference

    @Volatile
    private var initialized = false

    /** Reads the persisted preference; idempotent. */
    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val stored = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MODE, null)
        _preference.value = DarkModePreference.parse(stored) ?: DarkModePreference.SYSTEM
    }

    /** Changes the preference and persists it. */
    fun setDarkMode(context: Context, preference: DarkModePreference) {
        initialize(context)
        _preference.value = preference
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, preference.id)
            .apply()
    }

    /** Applies the app.yaml default only when the user has not chosen yet. */
    fun applyDefault(context: Context, preference: DarkModePreference) {
        initialize(context)
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .contains(KEY_MODE)
        if (!stored && _preference.value == DarkModePreference.SYSTEM) {
            _preference.value = preference
        }
    }

    /** Current preference as an id ("light"/"dark"/"system"). */
    fun currentId(): String = _preference.value.id

    /**
     * Resolves the preference with the system setting. The generated theme calls it;
     * it reads Compose state, so any change recomposes.
     */
    fun isDark(systemDark: Boolean): Boolean {
        ensureInitialized()
        return when (_preference.value) {
            DarkModePreference.SYSTEM -> systemDark
            DarkModePreference.ALWAYS -> true
            DarkModePreference.NEVER -> false
        }
    }

    /** Composable variant (reads the system setting by itself). */
    @Composable
    fun isDarkTheme(): Boolean {
        val preference = _preference.value
        return when (preference) {
            DarkModePreference.SYSTEM -> isSystemInDarkTheme()
            DarkModePreference.ALWAYS -> true
            DarkModePreference.NEVER -> false
        }
    }

    private fun ensureInitialized() {
        if (initialized) return
        runCatching { initialize(KoinJavaComponent.getKoin().get<Context>()) }
    }
}
