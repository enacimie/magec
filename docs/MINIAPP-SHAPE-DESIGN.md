# Design: MiniAppShape

## Overview

The MiniAppShape component manages mini-app shapes. It lets mini-apps define custom corner radii and apply them to their components.

## Responsibilities

1. **Load** shapes from mini-apps
2. **Validate** shape values
3. **Apply** shapes to the UI
4. **Maintain** consistencia with theme general

## Architecture

```
MiniAppShape
├── ShapeParser (shapes parser)
├── ShapeValidator (shape validator)
├── ShapeApplier (shapes aplicador)
└── ShapeSchemeGenerator (shapes schema)
```

## shape Flow

```
1. MiniAppShape.load(miniAppId)
   └── Read theme.yaml
   └── ShapeParser.parse(yaml)
   └── Return MiniAppShapeScheme
   
2. MiniAppShape.validate(scheme)
   └── ShapeValidator.validate(scheme)
       └── Check values positivos
       └── Check values razonables
       └── Return ValidationResult
   
3. MiniAppShape.apply(scheme)
   └── ShapeApplier.apply(scheme)
       └── Apply to MaterialTheme
```

## Components

### MiniAppShape

```kotlin
class MiniAppShape(
    private val parser: ShapeParser,
    private val validator: ShapeValidator,
    private val applier: ShapeApplier,
    private val schemeGenerator: ShapeSchemeGenerator
) {
    /**
     * Loads the shapes schema of the mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppShapeScheme {
        return parser.parse(miniAppId)
    }
    
    /**
     * Validates a shapes schema.
     */
    fun validate(scheme: MiniAppShapeScheme): ShapeValidationResult {
        return validator.validate(scheme)
    }
    
    /**
     * Applies a shapes schema.
     */
    @Composable
    fun Apply(scheme: MiniAppShapeScheme?, content: @Composable () -> Unit) {
        applier.Apply(scheme, content)
    }
    
    /**
     * Genera a shapes schema.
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
        
        // Check values positivos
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
        
        // Check values razonables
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
        
        // Check progression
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

### Modelos data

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

## UI integration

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

## Error handling

```kotlin
sealed class ShapeException(message: String) : Exception(message) {
    class InvalidShape(message: String) : ShapeException(message)
    class NegativeValue(message: String) : ShapeException(message)
    class ValueTooLarge(message: String) : ShapeException(message)
}
```

## Performance

### Objetivos

- **Loads:** < 10ms
- **Validation:** < 5ms
- **App:** < 5ms

### Optimizations

1. **shapes cache** - shapes in memory
2. **incremental validation** - validate only changes
3. **efficient computation** - shapes precalculadas

## Security

1. **values validation** - only values positivos
2. **size limit** - values < 100
3. **Progression** - small <= medium <= large <= extraLarge

## Next steps

1. Implement `MiniAppShape`
2. Implement `ShapeParser`
3. Implement `ShapeValidator`
4. Implement `ShapeApplier`
5. Implement `ShapeSchemeGenerator`
6. Tests unitarios
