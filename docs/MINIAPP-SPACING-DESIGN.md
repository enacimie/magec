# Diseño: MiniAppSpacing

## Visión general

El MiniAppSpacing es el componente que gestiona el espaciado de las mini-apps. Permite que las mini-apps definan valores de espaciado personalizados y los apliquen a sus componentes.

## Responsabilidades

1. **Cargar** espaciado desde mini-apps
2. **Validar** valores de espaciado
3. **Aplicar** espaciado a la UI
4. **Mantener** consistencia con el tema general

## Arquitectura

```
MiniAppSpacing
├── SpacingParser (parser de espaciado)
├── SpacingValidator (validador de espaciado)
├── SpacingApplier (aplicador de espaciado)
└── SpacingSchemeGenerator (esquema de espaciado)
```

## Flujo de espaciado

```
1. MiniAppSpacing.load(miniAppId)
   └── Leer theme.yaml
   └── SpacingParser.parse(yaml)
   └── Retornar MiniAppSpacingScheme
   
2. MiniAppSpacing.validate(scheme)
   └── SpacingValidator.validate(scheme)
       └── Verificar valores positivos
       └── Verificar valores razonables
       └── Retornar ValidationResult
   
3. MiniAppSpacing.apply(scheme)
   └── SpacingApplier.apply(scheme)
       └── Aplicar a componentes
```

## Componentes

### MiniAppSpacing

```kotlin
class MiniAppSpacing(
    private val parser: SpacingParser,
    private val validator: SpacingValidator,
    private val applier: SpacingApplier,
    private val schemeGenerator: SpacingSchemeGenerator
) {
    /**
     * Carga el esquema de espaciado de una mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppSpacingScheme {
        return parser.parse(miniAppId)
    }
    
    /**
     * Valida un esquema de espaciado.
     */
    fun validate(scheme: MiniAppSpacingScheme): SpacingValidationResult {
        return validator.validate(scheme)
    }
    
    /**
     * Aplica un esquema de espaciado.
     */
    @Composable
    fun Apply(scheme: MiniAppSpacingScheme?, content: @Composable () -> Unit) {
        applier.Apply(scheme, content)
    }
    
    /**
     * Genera un esquema de espaciado.
     */
    fun generateScheme(scheme: MiniAppSpacingScheme): SpacingScheme {
        return schemeGenerator.generate(scheme)
    }
}
```

### SpacingParser

```kotlin
class SpacingParser {
    private val yaml = Yaml()
    
    suspend fun parse(miniAppId: String): MiniAppSpacingScheme {
        val themeFile = File(context.filesDir, "miniapps/$miniAppId/theme.yaml")
        
        if (!themeFile.exists()) {
            return MiniAppSpacingScheme.DEFAULT
        }
        
        val data = yaml.load<Map<String, Any>>(themeFile.readText())
        
        return MiniAppSpacingScheme(
            xs = (data["spacingXs"] as? Number)?.toInt() ?: 2,
            sm = (data["spacingSm"] as? Number)?.toInt() ?: 4,
            md = (data["spacingMd"] as? Number)?.toInt() ?: 8,
            lg = (data["spacingLg"] as? Number)?.toInt() ?: 16,
            xl = (data["spacingXl"] as? Number)?.toInt() ?: 24,
            xxl = (data["spacingXxl"] as? Number)?.toInt() ?: 32
        )
    }
}
```

### SpacingValidator

```kotlin
class SpacingValidator {
    
    fun validate(scheme: MiniAppSpacingScheme): SpacingValidationResult {
        val issues = mutableListOf<SpacingIssue>()
        
        // Verificar valores positivos
        listOf(
            "xs" to scheme.xs,
            "sm" to scheme.sm,
            "md" to scheme.md,
            "lg" to scheme.lg,
            "xl" to scheme.xl,
            "xxl" to scheme.xxl
        ).forEach { (name, value) ->
            if (value < 0) {
                issues.add(SpacingIssue(
                    code = "NEGATIVE_VALUE",
                    message = "Negative value for $name: $value",
                    severity = SpacingSeverity.ERROR
                ))
            }
        }
        
        // Verificar valores razonables
        listOf(
            "xs" to scheme.xs,
            "sm" to scheme.sm,
            "md" to scheme.md,
            "lg" to scheme.lg,
            "xl" to scheme.xl,
            "xxl" to scheme.xxl
        ).forEach { (name, value) ->
            if (value > 100) {
                issues.add(SpacingIssue(
                    code = "VALUE_TOO_LARGE",
                    message = "Value too large for $name: $value",
                    severity = SpacingSeverity.WARNING
                ))
            }
        }
        
        // Verificar progresión
        if (scheme.xs > scheme.sm) {
            issues.add(SpacingIssue(
                code = "INVALID_PROGRESSION",
                message = "xs (${scheme.xs}) should be <= sm (${scheme.sm})",
                severity = SpacingSeverity.WARNING
            ))
        }
        
        if (scheme.sm > scheme.md) {
            issues.add(SpacingIssue(
                code = "INVALID_PROGRESSION",
                message = "sm (${scheme.sm}) should be <= md (${scheme.md})",
                severity = SpacingSeverity.WARNING
            ))
        }
        
        if (scheme.md > scheme.lg) {
            issues.add(SpacingIssue(
                code = "INVALID_PROGRESSION",
                message = "md (${scheme.md}) should be <= lg (${scheme.lg})",
                severity = SpacingSeverity.WARNING
            ))
        }
        
        if (scheme.lg > scheme.xl) {
            issues.add(SpacingIssue(
                code = "INVALID_PROGRESSION",
                message = "lg (${scheme.lg}) should be <= xl (${scheme.xl})",
                severity = SpacingSeverity.WARNING
            ))
        }
        
        if (scheme.xl > scheme.xxl) {
            issues.add(SpacingIssue(
                code = "INVALID_PROGRESSION",
                message = "xl (${scheme.xl}) should be <= xxl (${scheme.xxl})",
                severity = SpacingSeverity.WARNING
            ))
        }
        
        return SpacingValidationResult(
            isValid = issues.none { it.severity == SpacingSeverity.ERROR },
            issues = issues
        )
    }
}
```

### SpacingApplier

```kotlin
class SpacingApplier {
    
    @Composable
    fun Apply(scheme: MiniAppSpacingScheme?, content: @Composable () -> Unit) {
        val spacing = scheme ?: MiniAppSpacingScheme.DEFAULT
        
        CompositionLocalProvider(
            LocalSpacing provides Spacing(
                xs = spacing.xs.dp,
                sm = spacing.sm.dp,
                md = spacing.md.dp,
                lg = spacing.lg.dp,
                xl = spacing.xl.dp,
                xxl = spacing.xxl.dp
            ),
            content = content
        )
    }
}

val LocalSpacing = staticCompositionLocalOf { Spacing() }

data class Spacing(
    val xs: Dp = 2.dp,
    val sm: Dp = 4.dp,
    val md: Dp = 8.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp
)
```

### SpacingSchemeGenerator

```kotlin
class SpacingSchemeGenerator {
    
    fun generate(scheme: MiniAppSpacingScheme): SpacingScheme {
        return SpacingScheme(
            xs = scheme.xs.dp,
            sm = scheme.sm.dp,
            md = scheme.md.dp,
            lg = scheme.lg.dp,
            xl = scheme.xl.dp,
            xxl = scheme.xxl.dp
        )
    }
}

data class SpacingScheme(
    val xs: Dp,
    val sm: Dp,
    val md: Dp,
    val lg: Dp,
    val xl: Dp,
    val xxl: Dp
)
```

### Modelos de datos

```kotlin
data class MiniAppSpacingScheme(
    val xs: Int,
    val sm: Int,
    val md: Int,
    val lg: Int,
    val xl: Int,
    val xxl: Int
) {
    companion object {
        val DEFAULT = MiniAppSpacingScheme(
            xs = 2,
            sm = 4,
            md = 8,
            lg = 16,
            xl = 24,
            xxl = 32
        )
    }
}

data class SpacingValidationResult(
    val isValid: Boolean,
    val issues: List<SpacingIssue>
)

data class SpacingIssue(
    val code: String,
    val message: String,
    val severity: SpacingSeverity
)

enum class SpacingSeverity {
    WARNING,
    ERROR
}
```

## Integración con UI

```kotlin
@Composable
fun SpacingScreen(
    viewModel: SpacingViewModel = koinViewModel()
) {
    val spacings by viewModel.spacings.collectAsState()
    
    LazyColumn {
        items(spacings.entries.toList(), key = { it.key }) { (miniAppId, scheme) ->
            SpacingCard(
                miniAppId = miniAppId,
                scheme = scheme
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class SpacingException(message: String) : Exception(message) {
    class InvalidSpacing(message: String) : SpacingException(message)
    class NegativeValue(message: String) : SpacingException(message)
    class ValueTooLarge(message: String) : SpacingException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 10ms
- **Validación:** < 5ms
- **Aplicación:** < 5ms

### Optimizaciones

1. **Caché de espaciado** — espaciado en memoria
2. **Validación incremental** — validar solo cambios
3. **CompositionLocal** — propagación eficiente

## Seguridad

1. **Validación de valores** — solo valores positivos
2. **Límite de tamaño** — valores < 100
3. **Progresión** — xs <= sm <= md <= lg <= xl <= xxl

## Próximos pasos

1. Implementar `MiniAppSpacing`
2. Implementar `SpacingParser`
3. Implementar `SpacingValidator`
4. Implementar `SpacingApplier`
5. Implementar `SpacingSchemeGenerator`
6. Tests unitarios
