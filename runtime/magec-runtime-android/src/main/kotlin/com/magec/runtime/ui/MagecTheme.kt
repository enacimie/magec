package com.magec.runtime.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.pow

object ContrastMath {
    fun linearize(c: Double): Double =
        if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red.toDouble())
        val g = linearize(color.green.toDouble())
        val b = linearize(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun ensureAAA(bg: Color, fg: Color, targetRatio: Double = 7.0): Color {
        if (contrastRatio(fg, bg) >= targetRatio) return bg
        val fgLum = relativeLuminance(fg)
        val darken = fgLum > 0.5
        var r = bg.red
        var g = bg.green
        var b = bg.blue
        repeat(100) {
            if (darken) {
                r *= 0.97f
                g *= 0.97f
                b *= 0.97f
            } else {
                r += (1f - r) * 0.03f
                g += (1f - g) * 0.03f
                b += (1f - b) * 0.03f
            }
            val candidate = Color(r, g, b, 1f)
            if (contrastRatio(fg, candidate) >= targetRatio) return candidate
        }
        return if (darken) Color.Black else Color.White
    }

    fun bestTextColor(bg: Color): Color {
        val whiteRatio = contrastRatio(Color.White, bg)
        val blackRatio = contrastRatio(Color.Black, bg)
        return if (whiteRatio >= blackRatio) Color.White else Color.Black
    }
}

data class MagecPalette(
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val error: Color,
    val onError: Color,
)

fun buildAccessiblePalette(
    primary: Color,
    secondary: Color,
    surface: Color,
    isDark: Boolean,
): MagecPalette {
    val actualSurface = if (isDark) Color(0xFF1C1B1F) else surface
    val onSurface = if (isDark) Color(0xFFE6E1E5) else ContrastMath.bestTextColor(actualSurface)
    val onSurfaceVariant = if (isDark) Color(0xFFCAC4D0) else Color(0xFF49454F)

    val onPrimary = ContrastMath.bestTextColor(primary)
    val adjustedPrimary = ContrastMath.ensureAAA(primary, onPrimary)

    val onSecondary = ContrastMath.bestTextColor(secondary)
    val adjustedSecondary = ContrastMath.ensureAAA(secondary, onSecondary)

    val error = Color(0xFFA7221C)
    val onError = ContrastMath.bestTextColor(error)

    return MagecPalette(
        primary = adjustedPrimary,
        onPrimary = onPrimary,
        secondary = adjustedSecondary,
        onSecondary = onSecondary,
        surface = actualSurface,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        error = error,
        onError = onError,
    )
}

object MagecDefaults {
    @Composable
    fun outlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.primary,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    )

    @Composable
    fun buttonColors() = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    )
}

@Composable
fun MagecTheme(
    primary: Color,
    secondary: Color,
    surface: Color = Color.White,
    darkTheme: Boolean = isSystemInDarkTheme(),
    cornerRadius: Float = 8f,
    content: @Composable () -> Unit,
) {
    val palette = buildAccessiblePalette(primary, secondary, surface, darkTheme)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            onSecondary = palette.onSecondary,
            surface = palette.surface,
            onSurface = palette.onSurface,
            onSurfaceVariant = palette.onSurfaceVariant,
            error = palette.error,
            onError = palette.onError,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            onSecondary = palette.onSecondary,
            surface = palette.surface,
            onSurface = palette.onSurface,
            onSurfaceVariant = palette.onSurfaceVariant,
            error = palette.error,
            onError = palette.onError,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = magecShapes(cornerRadius),
        content = content,
    )
}

/**
 * Material 3 shapes derived from a base corner radius (dp). `theme.rounding`
 * maps to this radius, so the setting actually changes the UI instead of being
 * ignored.
 */
private fun magecShapes(cornerDp: Float): androidx.compose.material3.Shapes {
    val c = cornerDp.coerceAtLeast(0f)
    return androidx.compose.material3.Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape((c * 0.5f).dp),
        small = androidx.compose.foundation.shape.RoundedCornerShape((c * 0.75f).dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(c.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape((c * 1.5f).dp),
        extraLarge = androidx.compose.foundation.shape.RoundedCornerShape((c * 2f).dp),
    )
}
