# Diseño: MiniAppShape

## Visión general

El MiniAppShape es el componente que gestiona las formas de las mini-apps. Permite que las mini-apps definan radios de borde personalizados y los apliquen a sus componentes.

## Responsabilidades

1. **Cargar** formas desde mini-apps
2. **Validar** valores de forma
3. **Aplicar** formas a la UI
4. **Mantener** consistencia con el tema general

## Arquitectura

```
MiniAppShape
├── ShapeParser (parser de formas)
├── ShapeValidator (validador de formas)
├── ShapeApplier (aplicador de formas)
└── ShapeSchemeGenerator (esquema de formas)
```

## Flujo de forma

```
1. MiniAppShape.load(miniAppId)
   └── Leer theme.yaml
   └── ShapeParser.parse(yaml)
   └── Retornar MiniAppShapeScheme
   
2. MiniAppShape.validate(scheme)
   └── ShapeValidator.validate(scheme)
       └── Verificar valores positivos
       └── Verificar valores razonables
       └── Retornar ValidationResult
   
3. MiniAppShape.apply(scheme)
   └── ShapeApplier.apply(scheme)
       └── Aplicar a MaterialTheme
```

## Componentes

### MiniAppShape

```kotlin
class MiniAppShape(
    private val parser: ShapeParser,
    private val validator: ShapeValidator,
    private val applier: ShapeApplier,
    private val schemeGenerator: ShapeSchemeGenerator
) {
    /**
     * Carga el esquema de formas de una mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppShapeScheme {
        return parser.parse(miniAppId)
    }
    
    /**
     * Valida un esquema de formas.
     */
    fun validate(scheme: MiniAppShapeScheme): ShapeValidationResult {
        return validator.validate(scheme)
    }
    
    /**
     * Aplica un esquema de formas.
     */
    @Composable
    fun Apply(scheme: MiniAppShapeScheme?, content: @Composable () -> Unit) {
        applier.Apply(scheme, content)
    }
    
    /**
     * Genera un esquema de formas.
     */
    fun generateScheme(scheme: MiniAppShapeScheme): Shapes {
        return schemeGenerator.generate(scheme)
    }
}
```

### ShapeParser

```kotlin
class ShapeParser {
    private val yaml = Yaml()
    
    suspend fun parse(miniAppId: String): MiniAppShapeScheme {
        val themeFile = File(context.filesDir, "miniapps/$miniAppId/theme.yaml")
        
        if (!themeFile.exists()) {
            return MiniAppShapeScheme.DEFAULT
        }
        
        val data = yaml.load<Map<String, Any>>(themeFile.readText())
        
        return MiniAppShapeScheme(
            small = (data["shapeSmall"] as? Number)?.toInt() ?: 4,
            medium = (data["shapeMedium"] as? Number)?.toInt() ?: 8,
            large = (data["shapeLarge"] as? Number)?.toInt() ?: 16,
            extraLarge = (data["shapeExtraLarge"] as? Number)?.toInt() ?: 24
        )
    }
}
```

### ShapeValidator

```kotlin
class ShapeValidator {
    
    fun validate(scheme: MiniAppShapeScheme): ShapeValidationResult {
        val issues = mutableListOf<ShapeIssue>()
        
        // Verificar valores positivos
        listOf(
            "small" to scheme.small,
            "medium" to scheme.medium,
            "large" to scheme.large,
            "extraLarge" to scheme.extraLarge
        ).forEach { (name, value) ->
            if (value < 0) {
                issues.add(ShapeIssue(
                    code = "NEGATIVE_VALUE",
                    message = "Negative value for $name: $value",
                    severity = ShapeSeverity.ERROR
                ))
            }
        }
        
        // Verificar valores razonables
        listOf(
            "small" to scheme.small,
            "medium" to scheme.medium,
            "large" to scheme.large,
            "extraLarge" to scheme.extraLarge
        ).forEach { (name, value) ->
            if (value > 100) {
                issues.add(ShapeIssue(
                    code = "VALUE_TOO_LARGE",
                    message = "Value too large for $name: $value",
                    severity = ShapeSeverity.WARNING
                ))
            }
        }
        
        // Verificar progresión
        if (scheme.small > scheme.medium) {
            issues.add(ShapeIssue(
                code = "INVALID_PROGRESSION",
                message = "small (${scheme.small}) should be <= medium (${scheme.medium})",
                severity = ShapeSeverity.WARNING
            ))
        }
        
        if (scheme.medium > scheme.large) {
            issues.add(ShapeIssue(
                code = "INVALID_PROGRESSION",
                message = "medium (${scheme.medium}) should be <= large (${scheme.large})",
                severity = ShapeSeverity.WARNING
            ))
        }
        
        if (scheme.large > scheme.extraLarge) {
            issues.add(ShapeIssue(
                code = "INVALID_PROGRESSION",
                message = "large (${scheme.large}) should be <= extraLarge (${scheme.extraLarge})",
                severity = ShapeSeverity.WARNING
            ))
        }
        
        return ShapeValidationResult(
            isValid = issues.none { it.severity == ShapeSeverity.ERROR },
            issues = issues
        )
    }
}
```

### ShapeApplier

```kotlin
class ShapeApplier {
    
    @Composable
    fun Apply(scheme: MiniAppShapeScheme?, content: @Composable () -> Unit) {
        val shapes = if (scheme != null) {
            Shapes(
                small = RoundedCornerShape(scheme.small.dp),
                medium = RoundedCornerShape(scheme.medium.dp),
                large = RoundedCornerShape(scheme.large.dp),
                extraLarge = RoundedCornerShape(scheme.extraLarge.dp)
            )
        } else {
            Shapes()
        }
        
        MaterialTheme(
            shapes = shapes,
            content = content
        )
    }
}
```

### ShapeSchemeGenerator

```kotlin
class ShapeSchemeGenerator {
    
    fun generate(scheme: MiniAppShapeScheme): Shapes {
        return Shapes(
            small = RoundedCornerShape(scheme.small.dp),
            medium = RoundedCornerShape(scheme.medium.dp),
            large = RoundedCornerShape(scheme.large.dp),
            extraLarge = RoundedCornerShape(scheme.extraLarge.dp)
        )
    }
}
```

### Modelos de datos

```kotlin
data class MiniAppShapeScheme(
    val small: Int,
    val medium: Int,
    val large: Int,
    val extraLarge: Int
) {
    companion object {
        val DEFAULT = MiniAppShapeScheme(
            small = 4,
            medium = 8,
            large = 16,
            extraLarge = 24
        )
    }
}

data class ShapeValidationResult(
    val isValid: Boolean,
    val issues: List<ShapeIssue>
)

data class ShapeIssue(
    val code: String,
    val message: String,
    val severity: ShapeSeverity
)

enum class ShapeSeverity {
    WARNING,
    ERROR
}
```

## Integración con UI

```kotlin
@Composable
fun ShapeScreen(
    viewModel: ShapeViewModel = koinViewModel()
) {
    val shapes by viewModel.shapes.collectAsState()
    
    LazyColumn {
        items(shapes.entries.toList(), key = { it.key }) { (miniAppId, scheme) ->
            ShapeCard(
                miniAppId = miniAppId,
                scheme = scheme
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ShapeException(message: String) : Exception(message) {
    class InvalidShape(message: String) : ShapeException(message)
    class NegativeValue(message: String) : ShapeException(message)
    class ValueTooLarge(message: String) : ShapeException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 10ms
- **Validación:** < 5ms
- **Aplicación:** < 5ms

### Optimizaciones

1. **Caché de formas** — formas en memoria
2. **Validación incremental** — validar solo cambios
3. **Cálculo eficiente** — formas precalculadas

## Seguridad

1. **Validación de valores** — solo valores positivos
2. **Límite de tamaño** — valores < 100
3. **Progresión** — small <= medium <= large <= extraLarge

## Próximos pasos

1. Implementar `MiniAppShape`
2. Implementar `ShapeParser`
3. Implementar `ShapeValidator`
4. Implementar `ShapeApplier`
5. Implementar `ShapeSchemeGenerator`
6. Tests unitarios
