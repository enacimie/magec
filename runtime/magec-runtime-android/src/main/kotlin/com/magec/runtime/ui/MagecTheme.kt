package com.magec.runtime.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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

    /**
     * Brand pair (background, text). Two conditions must hold together: the text
     * reaches the AAA target on the brand (WCAG 1.4.6), and the brand stays
     * distinguishable from the page so the component itself is visible
     * (WCAG 1.4.11, 3:1). A brand that satisfies both is kept unchanged;
     * otherwise the background is pushed AWAY from the page color, which is the
     * only direction that satisfies both conditions at once (darkening under a
     * light page with light text, lightening under a dark page with dark text -
     * the latter is the tonal direction Material 3 takes for dark schemes).
     */
    fun accessibleBrand(
        bg: Color,
        surface: Color,
        targetRatio: Double = 7.0,
        boundaryRatio: Double = 3.0,
    ): Pair<Color, Color> {
        val white = contrastRatio(Color.White, bg)
        val black = contrastRatio(Color.Black, bg)
        val bestFg = if (white >= black) Color.White else Color.Black
        if (maxOf(white, black) >= targetRatio && contrastRatio(bg, surface) >= boundaryRatio) {
            return bg to bestFg
        }
        return if (relativeLuminance(surface) > 0.5) {
            darkenToward(bg, Color.White, targetRatio, surface, boundaryRatio) to Color.White
        } else {
            lightenToward(bg, Color.Black, targetRatio, surface, boundaryRatio) to Color.Black
        }
    }

    /**
     * Brand color used AS text or icon on the page (dialog and text buttons,
     * section headings, validation messages, chart marks). The raw brand cannot
     * serve this role: a saturated brand that hosts white text at 7.87:1 collapses
     * to ~4.9:1 when painted on a white page, and any dark brand collapses on a
     * dark page. Same direction logic as [accessibleBrand].
     */
    fun brandTextOnSurface(brand: Color, surface: Color, targetRatio: Double = 7.0): Color {
        if (contrastRatio(brand, surface) >= targetRatio) return brand
        // The loop reference is the SURFACE: the brand is itself the text here,
        // so the target is brand-vs-page, not text-vs-brand.
        return if (relativeLuminance(surface) > 0.5) {
            darkenToward(brand, surface, targetRatio)
        } else {
            lightenToward(brand, surface, targetRatio)
        }
    }

    private fun lightenToward(
        bg: Color,
        reference: Color,
        target: Double,
        against: Color? = null,
        boundary: Double = 3.0,
    ): Color {
        var r = bg.red
        var g = bg.green
        var b = bg.blue
        repeat(400) {
            r += (1f - r) * 0.02f
            g += (1f - g) * 0.02f
            b += (1f - b) * 0.02f
            val candidate = Color(r, g, b, 1f)
            val textOk = contrastRatio(reference, candidate) >= target
            val boundaryOk = against == null || contrastRatio(candidate, against) >= boundary
            if (textOk && boundaryOk) return candidate
        }
        return Color.White
    }

    private fun darkenToward(
        bg: Color,
        reference: Color,
        target: Double,
        against: Color? = null,
        boundary: Double = 3.0,
    ): Color {
        var r = bg.red
        var g = bg.green
        var b = bg.blue
        repeat(400) {
            r *= 0.98f
            g *= 0.98f
            b *= 0.98f
            val candidate = Color(r, g, b, 1f)
            val textOk = contrastRatio(reference, candidate) >= target
            val boundaryOk = against == null || contrastRatio(candidate, against) >= boundary
            if (textOk && boundaryOk) return candidate
        }
        return Color.Black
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
    val primaryText: Color,
    val secondaryText: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val error: Color,
    val onError: Color,
    val errorText: Color,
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

    // One rule for both themes: the brand must host its text at 7:1 and stay 3:1
    // away from the page. See ContrastMath.accessibleBrand.
    val p = ContrastMath.accessibleBrand(primary, actualSurface)
    val adjustedPrimary = p.first
    val onPrimary = p.second
    val s = ContrastMath.accessibleBrand(secondary, actualSurface)
    val adjustedSecondary = s.first
    val onSecondary = s.second

    val error = Color(0xFFA7221C)
    val onError = ContrastMath.bestTextColor(error)
    // Validation messages, delete actions and error icons are painted with the
    // error color ON the surface; the raw red is only 5.9:1 on white and 2.4:1
    // on the dark surface, so the slot is resolved against the surface too.
    val errorText = ContrastMath.brandTextOnSurface(error, actualSurface)

    return MagecPalette(
        primary = adjustedPrimary,
        onPrimary = onPrimary,
        secondary = adjustedSecondary,
        onSecondary = onSecondary,
        primaryText = ContrastMath.brandTextOnSurface(adjustedPrimary, actualSurface),
        secondaryText = ContrastMath.brandTextOnSurface(adjustedSecondary, actualSurface),
        surface = actualSurface,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        error = error,
        onError = onError,
        errorText = errorText,
    )
}

object MagecDefaults {
    @Composable
    fun outlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
        focusedLabelColor = MaterialTheme.colorScheme.onSurface,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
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

    /**
     * Filled button colors bound to the *verified* palette pair
     * (primary/onPrimary). Compose's default derives the container from the
     * tonal palette, which is not under the contrast guarantee; sampling a
     * generated app showed the default container is not our adjusted
     * primary.
     */
    @Composable
    fun buttonColors() = ButtonDefaults.buttonColors(
        containerColor = LocalMagecPalette.current.primary,
        contentColor = LocalMagecPalette.current.onPrimary,
        disabledContainerColor = MaterialTheme.colorScheme.onSurfaceVariant,
        disabledContentColor = MaterialTheme.colorScheme.surface,
    )

    @Composable
    fun fabContainerColor(): Color = LocalMagecPalette.current.primary

    @Composable
    fun fabContentColor(): Color = LocalMagecPalette.current.onPrimary

    @Composable
    fun textButtonColors(): ButtonColors {
        val palette = LocalMagecPalette.current
        return ButtonDefaults.textButtonColors(
            contentColor = palette.primaryText,
            disabledContentColor = palette.onSurfaceVariant,
        )
    }

    @Composable
    fun filterChipColors() = FilterChipDefaults.filterChipColors(
        selectedContainerColor = LocalMagecPalette.current.primary,
        selectedLabelColor = LocalMagecPalette.current.onPrimary,
        selectedTrailingIconColor = LocalMagecPalette.current.onPrimary,
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.onSurface,
    )
}

/**
 * The verified palette (every text pair >= 7:1) exposed to components that
 * need brand slots beyond what Material 3's ColorScheme carries, so button
 * and chip colors bind to measured values instead of tonal defaults.
 */
val LocalMagecPalette = staticCompositionLocalOf {
    buildAccessiblePalette(Color(0xFF2563EB), Color(0xFF7C3AED), Color.White, false)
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
            primary = palette.primaryText,
            onPrimary = palette.onPrimary,
            secondary = palette.secondaryText,
            onSecondary = palette.onSecondary,
            background = palette.surface,
            onBackground = palette.onSurface,
            surface = palette.surface,
            onSurface = palette.onSurface,
            onSurfaceVariant = palette.onSurfaceVariant,
            error = palette.errorText,
            onError = palette.onError,
            inverseSurface = Color(0xFFE6E1E5),
            inverseOnSurface = Color(0xFF1C1B1F),
        )
    } else {
        lightColorScheme(
            // The scheme's brand slots carry the TEXT role (TextButton labels,
            // dialog buttons, cursor, focus ring, chart marks), which is why
            // they are the surface-resolved variants. Container roles are bound
            // explicitly through MagecDefaults, never through these slots.
            primary = palette.primaryText,
            onPrimary = palette.onPrimary,
            secondary = palette.secondaryText,
            onSecondary = palette.onSecondary,
            background = palette.surface,
            onBackground = palette.onSurface,
            surface = palette.surface,
            onSurface = palette.onSurface,
            onSurfaceVariant = palette.onSurfaceVariant,
            error = palette.errorText,
            onError = palette.onError,
            inverseSurface = Color(0xFF1C1B1F),
            inverseOnSurface = Color(0xFFE6E1E5),
        )
    }

    CompositionLocalProvider(LocalMagecPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = magecShapes(cornerRadius),
            content = content,
        )
    }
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
