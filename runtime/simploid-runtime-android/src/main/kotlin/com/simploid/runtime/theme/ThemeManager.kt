package com.simploid.runtime.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class DarkModePreference {
    SYSTEM, ALWAYS, NEVER
}

class ThemeManager {
    var darkModePreference by mutableStateOf(DarkModePreference.SYSTEM)
        private set

    fun setDarkMode(preference: DarkModePreference) {
        darkModePreference = preference
    }

    @Composable
    fun isDarkTheme(): Boolean {
        return when (darkModePreference) {
            DarkModePreference.SYSTEM -> isSystemInDarkTheme()
            DarkModePreference.ALWAYS -> true
            DarkModePreference.NEVER -> false
        }
    }
}