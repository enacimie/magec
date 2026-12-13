# Design: MiniAppColor

## Overview

The MiniAppColor component manages mini-app colors. It lets mini-apps define custom color palettes and apply them to their screens.

## Responsibilities

1. **Load** colors from mini-apps
2. **Validate** colors (hex format, contrast)
3. **Apply** colors to the UI
4. **Guarantee** accessibility (WCAG contrast)

## Architecture

```
MiniAppColor
├── ColorParser (colors parser)
├── ColorValidator (color validator)
├── ColorApplier (colors aplicador)
└── ColorSchemeGenerator (colors schema)
```

## color Flow

```
1. MiniAppColor.load(miniAppId)
   └── Read theme.yaml
   └── ColorParser.parse(yaml)
   └── Return MiniAppColorPalette
   
2. MiniAppColor.validate(palette)
   └── ColorValidator.validate(palette)
       └── Check hex format
       └── Check contrast WCAG
       └── Return ValidationResult
   
3. MiniAppColor.apply(palette)
   └── ColorApplier.apply(palette)
       └── Apply to MaterialTheme
```

## Components

### MiniAppColor

```kotlin
class MiniAppColor(
    private val parser: ColorParser,
    private val validator: ColorValidator,
    private val applier: ColorApplier,
    private val schemeGenerator: ColorSchemeGenerator
) {
    /**
     * Loads the color palette of the mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppColorPalette {
        return parser.parse(miniAppId)
    }
    
    /**
     * Validates a color palette.
     */
    fun validate(palette: MiniAppColorPalette): ColorValidationResult {
        return validator.validate(palette)
    }
    
    /**
     * Applies a color palette.
     */
    @Composable
    fun Apply(palette: MiniAppColorPalette?, content: @Composable () -> Unit) {
        applier.Apply(palette, content)
    }
    
    /**
     * Genera a colors schema.
     */
    fun generateScheme(palette: MiniAppColorPalette): ColorScheme {
        return schemeGenerator.generate(palette)
    }
}
```

### ColorParser

```kotlin
class ColorParser {
    private val yaml = Yaml()
    
    suspend fun parse(miniAppId: String): MiniAppColorPalette {
        val themeFile = File(context.filesDir, "miniapps/$miniAppId/theme.yaml")
        
        if (!themeFile.exists()) {
            return MiniAppColorPalette.DEFAULT
        }
        
        val data = yaml.load<Map<String, Any>>(themeFile.readText())
        
        return MiniAppColorPalette(
            primary = data["primary"] as? String ?: "#2563EB",
            secondary = data["secondary"] as? String ?: "#7C3AED",
            surface = data["surface"] as? String ?: "#FFFFFF",
            background = data["background"] as? String ?: "#FFFFFF",
            onPrimary = data["onPrimary"] as? String ?: "#FFFFFF",
            onSecondary = data["onSecondary"] as? String ?: "#FFFFFF",
            onSurface = data["onSurface"] as? String ?: "#000000",
            onBackground = data["onBackground"] as? String ?: "#000000",
            error = data["error"] as? String ?: "#B00020",
            onError = data["onError"] as? String ?: "#FFFFFF"
        )
    }
}
```

### ColorValidator

```kotlin
class ColorValidator {
    
    fun validate(palette: MiniAppColorPalette): ColorValidationResult {
        val issues = mutableListOf<ColorIssue>()
        
        // Validate hex format
        listOf(
            "primary" to palette.primary,
            "secondary" to palette.secondary,
            "surface" to palette.surface,
            "background" to palette.background
        ).forEach { (name, color) ->
            if (!isValidHex(color)) {
                issues.add(ColorIssue(
                    code = "INVALID_HEX",
                    message = "Invalid hex color for $name: $color",
                    severity = ColorSeverity.ERROR
                ))
            }
        }
        
        // Validate contrast WCAG
        val contrastRatio = calculateContrastRatio(palette.onPrimary, palette.primary)
        if (contrastRatio < 4.5) {
            issues.add(ColorIssue(
                code = "LOW_CONTRAST",
                message = "Contrast ratio $contrastRatio is below 4.5:1 for onPrimary/primary",
                severity = ColorSeverity.WARNING
            ))
        }
        
        return ColorValidationResult(
            isValid = issues.none { it.severity == ColorSeverity.ERROR },
            issues = issues
        )
    }
    
    private fun isValidHex(color: String): Boolean {
        return color.matches(Regex("^#[0-9A-Fa-f]{6}$"))
    }
    
    private fun calculateContrastRatio(foreground: String, background: String): Double {
        val fgLuminance = relativeLuminance(parseColor(foreground))
        val bgLuminance = relativeLuminance(parseColor(background))
        
        val lighter = maxOf(fgLuminance, bgLuminance)
        val darker = minOf(fgLuminance, bgLuminance)
        
        return (lighter + 0.05) / (darker + 0.05)
    }
    
    private fun parseColor(hex: String): Triple<Double, Double, Double> {
        val r = hex.substring(1, 3).toInt(16) / 255.0
        val g = hex.substring(3, 5).toInt(16) / 255.0
        val b = hex.substring(5, 7).toInt(16) / 255.0
        return Triple(r, g, b)
    }
    
    private fun relativeLuminance(color: Triple<Double, Double, Double>): Double {
        val (r, g, b) = color
        val linearizedR = if (r <= 0.03928) r / 12.92 else Math.pow((r + 0.055) / 1.055, 2.4)
        val linearizedG = if (g <= 0.03928) g / 12.92 else Math.pow((g + 0.055) / 1.055, 2.4)
        val linearizedB = if (b <= 0.03928) b / 12.92 else Math.pow((b + 0.055) / 1.055, 2.4)
        return 0.2126 * linearizedR + 0.7152 * linearizedG + 0.0722 * linearizedB
    }
}
```

### ColorApplier

```kotlin
class ColorApplier {
    
    @Composable
    fun Apply(palette: MiniAppColorPalette?, content: @Composable () -> Unit) {
        val colorScheme = if (palette != null) {
            lightColorScheme(
                primary = Color(android.graphics.Color.parseColor(palette.primary)),
                secondary = Color(android.graphics.Color.parseColor(palette.secondary)),
                surface = Color(android.graphics.Color.parseColor(palette.surface)),
                background = Color(android.graphics.Color.parseColor(palette.background)),
                onPrimary = Color(android.graphics.Color.parseColor(palette.onPrimary)),
                onSecondary = Color(android.graphics.Color.parseColor(palette.onSecondary)),
                onSurface = Color(android.graphics.Color.parseColor(palette.onSurface)),
                onBackground = Color(android.graphics.Color.parseColor(palette.onBackground)),
                error = Color(android.graphics.Color.parseColor(palette.error)),
                onError = Color(android.graphics.Color.parseColor(palette.onError))
            )
        } else {
            lightColorScheme()
        }
        
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
```

### ColorSchemeGenerator

```kotlin
class ColorSchemeGenerator {
    
    fun generate(palette: MiniAppColorPalette): ColorScheme {
        return lightColorScheme(
            primary = Color(android.graphics.Color.parseColor(palette.primary)),
            secondary = Color(android.graphics.Color.parseColor(palette.secondary)),
            surface = Color(android.graphics.Color.parseColor(palette.surface)),
            background = Color(android.graphics.Color.parseColor(palette.background)),
            onPrimary = Color(android.graphics.Color.parseColor(palette.onPrimary)),
            onSecondary = Color(android.graphics.Color.parseColor(palette.onSecondary)),
            onSurface = Color(android.graphics.Color.parseColor(palette.onSurface)),
            onBackground = Color(android.graphics.Color.parseColor(palette.onBackground)),
            error = Color(android.graphics.Color.parseColor(palette.error)),
            onError = Color(android.graphics.Color.parseColor(palette.onError))
        )
    }
}
```

### Modelos data

```kotlin
data class MiniAppColorPalette(
    val primary: String,
    val secondary: String,
    val surface: String,
    val background: String,
    val onPrimary: String,
    val onSecondary: String,
    val onSurface: String,
    val onBackground: String,
    val error: String,
    val onError: String
) {
    companion object {
        val DEFAULT = MiniAppColorPalette(
            primary = "#2563EB",
            secondary = "#7C3AED",
            surface = "#FFFFFF",
            background = "#FFFFFF",
            onPrimary = "#FFFFFF",
            onSecondary = "#FFFFFF",
            onSurface = "#000000",
            onBackground = "#000000",
            error = "#B00020",
            onError = "#FFFFFF"
        )
    }
}

data class ColorValidationResult(
    val isValid: Boolean,
    val issues: List<ColorIssue>
)

data class ColorIssue(
    val code: String,
    val message: String,
    val severity: ColorSeverity
)

enum class ColorSeverity {
    WARNING,
    ERROR
}
```

## UI integration

```kotlin
@Composable
fun ColorScreen(
    viewModel: ColorViewModel = koinViewModel()
) {
    val colors by viewModel.colors.collectAsState()
    
    LazyColumn {
        items(colors.entries.toList(), key = { it.key }) { (miniAppId, palette) ->
            ColorCard(
                miniAppId = miniAppId,
                palette = palette
            )
        }
    }
}
```

## Error handling

```kotlin
sealed class ColorException(message: String) : Exception(message) {
    class InvalidColor(message: String) : ColorException(message)
    class LowContrast(message: String) : ColorException(message)
    class ParseFailed(message: String) : ColorException(message)
}
```

## Performance

### Objetivos

- **Loads:** < 10ms
- **Validation:** < 5ms
- **App:** < 5ms

### Optimizations

1. **colors cache** - colors in memory
2. **incremental validation** - validate only changes
3. **efficient computation** - contrast optimized

## Security

1. **format validation** - only hex valid
2. **Contrast WCAG** - garantizar accessibility
3. **colors limit** - maximum 20 colors per mini-app

## Next steps

1. Implement `MiniAppColor`
2. Implement `ColorParser`
3. Implement `ColorValidator`
4. Implement `ColorApplier`
5. Implement `ColorSchemeGenerator`
6. Tests unitarios
