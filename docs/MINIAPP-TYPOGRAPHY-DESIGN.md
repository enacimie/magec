# Diseño: MiniAppTypography

## Visión general

El MiniAppTypography es el componente que gestiona la tipografía de las mini-apps. Permite que las mini-apps definan estilos de texto personalizados y los apliquen a sus pantallas.

## Responsabilidades

1. **Cargar** tipografía desde mini-apps
2. **Validar** valores de tipografía
3. **Aplicar** tipografía a la UI
4. **Mantener** consistencia con el tema general

## Arquitectura

```
MiniAppTypography
├── TypographyParser (parser de tipografía)
├── TypographyValidator (validador de tipografía)
├── TypographyApplier (aplicador de tipografía)
└── TypographySchemeGenerator (esquema de tipografía)
```

## Flujo de tipografía

```
1. MiniAppTypography.load(miniAppId)
   └── Leer theme.yaml
   └── TypographyParser.parse(yaml)
   └── Retornar MiniAppTypographyScheme
   
2. MiniAppTypography.validate(scheme)
   └── TypographyValidator.validate(scheme)
       └── Verificar valores positivos
       └── Verificar valores razonables
       └── Retornar ValidationResult
   
3. MiniAppTypography.apply(scheme)
   └── TypographyApplier.apply(scheme)
       └── Aplicar a MaterialTheme
```

## Componentes

### MiniAppTypography

```kotlin
class MiniAppTypography(
    private val parser: TypographyParser,
    private val validator: TypographyValidator,
    private val applier: TypographyApplier,
    private val schemeGenerator: TypographySchemeGenerator
) {
    /**
     * Carga el esquema de tipografía de una mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppTypographyScheme {
        return parser.parse(miniAppId)
    }
    
    /**
     * Valida un esquema de tipografía.
     */
    fun validate(scheme: MiniAppTypographyScheme): TypographyValidationResult {
        return validator.validate(scheme)
    }
    
    /**
     * Aplica un esquema de tipografía.
     */
    @Composable
    fun Apply(scheme: MiniAppTypographyScheme?, content: @Composable () -> Unit) {
        applier.Apply(scheme, content)
    }
    
    /**
     * Genera un esquema de tipografía.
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
        
        // Verificar valores positivos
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
        
        // Verificar valores razonables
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
        
        // Verificar lineHeight >= fontSize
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

### Modelos de datos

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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class TypographyException(message: String) : Exception(message) {
    class InvalidTypography(message: String) : TypographyException(message)
    class InvalidFontSize(message: String) : TypographyException(message)
    class InvalidLineHeight(message: String) : TypographyException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 10ms
- **Validación:** < 5ms
- **Aplicación:** < 5ms

### Optimizaciones

1. **Caché de tipografía** — tipografía en memoria
2. **Validación incremental** — validar solo cambios
3. **Cálculo eficiente** — tipografía precalculada

## Seguridad

1. **Validación de valores** — solo valores positivos
2. **Límite de tamaño** — valores < 100
3. **lineHeight >= fontSize** — garantizar legibilidad

## Próximos pasos

1. Implementar `MiniAppTypography`
2. Implementar `TypographyParser`
3. Implementar `TypographyValidator`
4. Implementar `TypographyApplier`
5. Implementar `TypographySchemeGenerator`
6. Tests unitarios
