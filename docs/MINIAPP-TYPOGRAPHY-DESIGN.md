# Design: MiniAppTypography

## Overview

The MiniAppTypography component manages mini-app typography. It lets mini-apps define custom text styles and apply them to their screens.

## Responsibilities

1. **Load** typography from mini-apps
2. **Validate** typography values
3. **Apply** typography to the UI
4. **Maintain** consistencia with theme general

## Architecture

```
MiniAppTypography
├── TypographyParser (typography parser)
├── TypographyValidator (typography validator)
├── TypographyApplier (typography aplicador)
└── TypographySchemeGenerator (typography schema)
```

## typography Flow

```
1. MiniAppTypography.load(miniAppId)
   └── Read theme.yaml
   └── TypographyParser.parse(yaml)
   └── Return MiniAppTypographyScheme
   
2. MiniAppTypography.validate(scheme)
   └── TypographyValidator.validate(scheme)
       └── Check values positivos
       └── Check values razonables
       └── Return ValidationResult
   
3. MiniAppTypography.apply(scheme)
   └── TypographyApplier.apply(scheme)
       └── Apply to MaterialTheme
```

## Components

### MiniAppTypography

```kotlin
class MiniAppTypography(
    private val parser: TypographyParser,
    private val validator: TypographyValidator,
    private val applier: TypographyApplier,
    private val schemeGenerator: TypographySchemeGenerator
) {
    /**
     * Loads the typography schema of the mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppTypographyScheme {
        return parser.parse(miniAppId)
    }
    
    /**
     * Validates a typography schema.
     */
    fun validate(scheme: MiniAppTypographyScheme): TypographyValidationResult {
        return validator.validate(scheme)
    }
    
    /**
     * Applies a typography schema.
     */
    @Composable
    fun Apply(scheme: MiniAppTypographyScheme?, content: @Composable () -> Unit) {
        applier.Apply(scheme, content)
    }
    
    /**
     * Genera a typography schema.
     */
    fun generateScheme(scheme: MiniAppTypographyScheme): Typography {
        return schemeGenerator.generate(scheme)
    }
}
```

### TypographyParser

```kotlin
class TypographyParser {
    private val yaml = Yaml()
    
    suspend fun parse(miniAppId: String): MiniAppTypographyScheme {
        val themeFile = File(context.filesDir, "miniapps/$miniAppId/theme.yaml")
        
        if (!themeFile.exists()) {
            return MiniAppTypographyScheme.DEFAULT
        }
        
        val data = yaml.load<Map<String, Any>>(themeFile.readText())
        
        return MiniAppTypographyScheme(
            fontFamily = data["fontFamily"] as? String ?: "System",
            fontSize = (data["fontSize"] as? Number)?.toInt() ?: 16,
            lineHeight = (data["lineHeight"] as? Number)?.toInt() ?: 24,
            letterSpacing = (data["letterSpacing"] as? Number)?.toFloat() ?: 0f,
            fontWeight = (data["fontWeight"] as? Number)?.toInt() ?: 400
        )
    }
}
```

### TypographyValidator

```kotlin
class TypographyValidator {
    
    fun validate(scheme: MiniAppTypographyScheme): TypographyValidationResult {
        val issues = mutableListOf<TypographyIssue>()
        
        // Check values positivos
        if (scheme.fontSize <= 0) {
            issues.add(TypographyIssue(
                code = "INVALID_FONT_SIZE",
                message = "Font size must be positive: ${scheme.fontSize}",
                severity = TypographySeverity.ERROR
            ))
        }
        
        if (scheme.lineHeight <= 0) {
            issues.add(TypographyIssue(
                code = "INVALID_LINE_HEIGHT",
                message = "Line height must be positive: ${scheme.lineHeight}",
                severity = TypographySeverity.ERROR
            ))
        }
        
        // Check values razonables
        if (scheme.fontSize > 100) {
            issues.add(TypographyIssue(
                code = "FONT_SIZE_TOO_LARGE",
                message = "Font size too large: ${scheme.fontSize}",
                severity = TypographySeverity.WARNING
            ))
        }
        
        if (scheme.lineHeight > 200) {
            issues.add(TypographyIssue(
                code = "LINE_HEIGHT_TOO_LARGE",
                message = "Line height too large: ${scheme.lineHeight}",
                severity = TypographySeverity.WARNING
            ))
        }
        
        // Check lineHeight >= fontSize
        if (scheme.lineHeight < scheme.fontSize) {
            issues.add(TypographyIssue(
                code = "LINE_HEIGHT_TOO_SMALL",
                message = "Line height (${scheme.lineHeight}) should be >= font size (${scheme.fontSize})",
                severity = TypographySeverity.WARNING
            ))
        }
        
        return TypographyValidationResult(
            isValid = issues.none { it.severity == TypographySeverity.ERROR },
            issues = issues
        )
    }
}
```

### TypographyApplier

```kotlin
class TypographyApplier {
    
    @Composable
    fun Apply(scheme: MiniAppTypographyScheme?, content: @Composable () -> Unit) {
        val typography = if (scheme != null) {
            Typography(
                bodyLarge = TextStyle(
                    fontSize = scheme.fontSize.sp,
                    lineHeight = scheme.lineHeight.sp,
                    letterSpacing = scheme.letterSpacing.sp,
                    fontWeight = FontWeight(scheme.fontWeight)
                )
            )
        } else {
            Typography()
        }
        
        MaterialTheme(
            typography = typography,
            content = content
        )
    }
}
```

### TypographySchemeGenerator

```kotlin
class TypographySchemeGenerator {
    
    fun generate(scheme: MiniAppTypographyScheme): Typography {
        return Typography(
            bodyLarge = TextStyle(
                fontSize = scheme.fontSize.sp,
                lineHeight = scheme.lineHeight.sp,
                letterSpacing = scheme.letterSpacing.sp,
                fontWeight = FontWeight(scheme.fontWeight)
            )
        )
    }
}
```

### Modelos data

```kotlin
data class MiniAppTypographyScheme(
    val fontFamily: String,
    val fontSize: Int,
    val lineHeight: Int,
    val letterSpacing: Float,
    val fontWeight: Int
) {
    companion object {
        val DEFAULT = MiniAppTypographyScheme(
            fontFamily = "System",
            fontSize = 16,
            lineHeight = 24,
            letterSpacing = 0f,
            fontWeight = 400
        )
    }
}

data class TypographyValidationResult(
    val isValid: Boolean,
    val issues: List<TypographyIssue>
)

data class TypographyIssue(
    val code: String,
    val message: String,
    val severity: TypographySeverity
)

enum class TypographySeverity {
    WARNING,
    ERROR
}
```

## UI integration

```kotlin
@Composable
fun TypographyScreen(
    viewModel: TypographyViewModel = koinViewModel()
) {
    val typographies by viewModel.typographies.collectAsState()
    
    LazyColumn {
        items(typographies.entries.toList(), key = { it.key }) { (miniAppId, scheme) ->
            TypographyCard(
                miniAppId = miniAppId,
                scheme = scheme
            )
        }
    }
}
```

## Error handling

```kotlin
sealed class TypographyException(message: String) : Exception(message) {
    class InvalidTypography(message: String) : TypographyException(message)
    class InvalidFontSize(message: String) : TypographyException(message)
    class InvalidLineHeight(message: String) : TypographyException(message)
}
```

## Performance

### Objetivos

- **Loads:** < 10ms
- **Validation:** < 5ms
- **App:** < 5ms

### Optimizations

1. **typography cache** - typography in memory
2. **incremental validation** - validate only changes
3. **efficient computation** - typography precalculada

## Security

1. **values validation** - only values positivos
2. **size limit** - values < 100
3. **lineHeight >= fontSize** — garantizar legibilidad

## Next steps

1. Implement `MiniAppTypography`
2. Implement `TypographyParser`
3. Implement `TypographyValidator`
4. Implement `TypographyApplier`
5. Implement `TypographySchemeGenerator`
6. Tests unitarios
