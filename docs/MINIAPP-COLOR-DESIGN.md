# Diseño: MiniAppColor

## Visión general

El MiniAppColor es el componente que gestiona los colores de las mini-apps. Permite que las mini-apps definan paletas de colores personalizadas y las apliquen a sus pantallas.

## Responsabilidades

1. **Cargar** colores desde mini-apps
2. **Validar** colores (formato hex, contraste)
3. **Aplicar** colores a la UI
4. **Garantizar** accesibilidad (contraste WCAG)

## Arquitectura

```
MiniAppColor
├── ColorParser (parser de colores)
├── ColorValidator (validador de colores)
├── ColorApplier (aplicador de colores)
└── ColorSchemeGenerator (esquema de colores)
```

## Flujo de color

```
1. MiniAppColor.load(miniAppId)
   └── Leer theme.yaml
   └── ColorParser.parse(yaml)
   └── Retornar MiniAppColorPalette
   
2. MiniAppColor.validate(palette)
   └── ColorValidator.validate(palette)
       └── Verificar formato hex
       └── Verificar contraste WCAG
       └── Retornar ValidationResult
   
3. MiniAppColor.apply(palette)
   └── ColorApplier.apply(palette)
       └── Aplicar a MaterialTheme
```

## Componentes

### MiniAppColor

```kotlin
class MiniAppColor(
    private val parser: ColorParser,
    private val validator: ColorValidator,
    private val applier: ColorApplier,
    private val schemeGenerator: ColorSchemeGenerator
) {
    /**
     * Carga la paleta de colores de una mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppColorPalette {
        return parser.parse(miniAppId)
    }
    
    /**
     * Valida una paleta de colores.
     */
    fun validate(palette: MiniAppColorPalette): ColorValidationResult {
        return validator.validate(palette)
    }
    
    /**
     * Aplica una paleta de colores.
     */
    @Composable
    fun Apply(palette: MiniAppColorPalette?, content: @Composable () -> Unit) {
        applier.Apply(palette, content)
    }
    
    /**
     * Genera un esquema de colores.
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
        
        // Validar formato hex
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
        
        // Validar contraste WCAG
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

### Modelos de datos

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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class ColorException(message: String) : Exception(message) {
    class InvalidColor(message: String) : ColorException(message)
    class LowContrast(message: String) : ColorException(message)
    class ParseFailed(message: String) : ColorException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 10ms
- **Validación:** < 5ms
- **Aplicación:** < 5ms

### Optimizaciones

1. **Caché de colores** — colores en memoria
2. **Validación incremental** — validar solo cambios
3. **Cálculo eficiente** — contraste optimizado

## Seguridad

1. **Validación de formato** — solo hex válido
2. **Contraste WCAG** — garantizar accesibilidad
3. **Límite de colores** — máximo 20 colores por mini-app

## Próximos pasos

1. Implementar `MiniAppColor`
2. Implementar `ColorParser`
3. Implementar `ColorValidator`
4. Implementar `ColorApplier`
5. Implementar `ColorSchemeGenerator`
6. Tests unitarios
