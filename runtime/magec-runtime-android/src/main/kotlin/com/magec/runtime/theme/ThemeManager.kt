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

    /** Id estable para app.yaml y acciones ("light"/"dark"/"system"). */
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
 * Estado global del tema.
 *
 * Es un singleton con estado observable de Compose: el tema generado
 * (`AppTheme`) lee [isDark] y por tanto **toda la app recompone** cuando el
 * plugin `theme` cambia la preferencia. La elección del usuario persiste en
 * `SharedPreferences`; el `defaultTheme` de app.yaml se aplica solo si el
 * usuario no ha elegido todavía (y no se persiste, para que cambiar el YAML
 * siga teniendo efecto).
 */
object ThemeManager {
    private const val PREFS = "magec_theme"
    private const val KEY_MODE = "mode"

    private val _preference = mutableStateOf(DarkModePreference.SYSTEM)

    /** Preferencia actual como estado de Compose. */
    val preference: State<DarkModePreference> get() = _preference

    @Volatile
    private var initialized = false

    /** Lee la preferencia persistida; idempotente. */
    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val stored = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MODE, null)
        _preference.value = DarkModePreference.parse(stored) ?: DarkModePreference.SYSTEM
    }

    /** Cambia la preferencia y la persiste. */
    fun setDarkMode(context: Context, preference: DarkModePreference) {
        initialize(context)
        _preference.value = preference
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, preference.id)
            .apply()
    }

    /** Aplica el default de app.yaml solo si el usuario no ha elegido aún. */
    fun applyDefault(context: Context, preference: DarkModePreference) {
        initialize(context)
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .contains(KEY_MODE)
        if (!stored && _preference.value == DarkModePreference.SYSTEM) {
            _preference.value = preference
        }
    }

    /** Preferencia actual como id ("light"/"dark"/"system"). */
    fun currentId(): String = _preference.value.id

    /**
     * Resuelve la preferencia con el ajuste del sistema. Lo llama el tema
     * generado; lee el estado de Compose, así que cualquier cambio recompone.
     */
    fun isDark(systemDark: Boolean): Boolean {
        ensureInitialized()
        return when (_preference.value) {
            DarkModePreference.SYSTEM -> systemDark
            DarkModePreference.ALWAYS -> true
            DarkModePreference.NEVER -> false
        }
    }

    /** Variante composable (lee el ajuste del sistema por sí misma). */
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
