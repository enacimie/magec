# Design: MiniAppAnimation

## Overview

The MiniAppAnimation component manages mini-app animations. It lets mini-apps define custom animations and apply them to their components.

## Responsibilities

1. **Load** animations from mini-apps
2. **Validate** animation values
3. **Apply** animations to the UI
4. **Maintain** consistencia with theme general

## Architecture

```
MiniAppAnimation
├── AnimationParser (animations parser)
├── AnimationValidator (animation validator)
├── AnimationApplier (animations aplicador)
└── AnimationSchemeGenerator (animations schema)
```

## animation Flow

```
1. MiniAppAnimation.load(miniAppId)
   └── Read theme.yaml
   └── AnimationParser.parse(yaml)
   └── Return MiniAppAnimationScheme
   
2. MiniAppAnimation.validate(scheme)
   └── AnimationValidator.validate(scheme)
       └── Check values positivos
       └── Check values razonables
       └── Return ValidationResult
   
3. MiniAppAnimation.apply(scheme)
   └── AnimationApplier.apply(scheme)
       └── Apply to components
```

## Components

### MiniAppAnimation

```kotlin
class MiniAppAnimation(
    private val parser: AnimationParser,
    private val validator: AnimationValidator,
    private val applier: AnimationApplier,
    private val schemeGenerator: AnimationSchemeGenerator
) {
    /**
     * Loads the animations schema of the mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppAnimationScheme {
        return parser.parse(miniAppId)
    }
    
    /**
     * Validates an animations schema.
     */
    fun validate(scheme: MiniAppAnimationScheme): AnimationValidationResult {
        return validator.validate(scheme)
    }
    
    /**
     * Applies an animations schema.
     */
    @Composable
    fun Apply(scheme: MiniAppAnimationScheme?, content: @Composable () -> Unit) {
        applier.Apply(scheme, content)
    }
    
    /**
     * Genera an animations schema.
     */
    fun generateScheme(scheme: MiniAppAnimationScheme): AnimationScheme {
        return schemeGenerator.generate(scheme)
    }
}
```

### AnimationParser

```kotlin
class AnimationParser {
    private val yaml = Yaml()
    
    suspend fun parse(miniAppId: String): MiniAppAnimationScheme {
        val themeFile = File(context.filesDir, "miniapps/$miniAppId/theme.yaml")
        
        if (!themeFile.exists()) {
            return MiniAppAnimationScheme.DEFAULT
        }
        
        val data = yaml.load<Map<String, Any>>(themeFile.readText())
        
        return MiniAppAnimationScheme(
            duration = (data["animationDuration"] as? Number)?.toInt() ?: 300,
            easing = data["animationEasing"] as? String ?: "ease-in-out",
            delay = (data["animationDelay"] as? Number)?.toInt() ?: 0
        )
    }
}
```

### AnimationValidator

```kotlin
class AnimationValidator {
    
    fun validate(scheme: MiniAppAnimationScheme): AnimationValidationResult {
        val issues = mutableListOf<AnimationIssue>()
        
        // Check values positivos
        if (scheme.duration < 0) {
            issues.add(AnimationIssue(
                code = "NEGATIVE_DURATION",
                message = "Animation duration must be positive: ${scheme.duration}",
                severity = AnimationSeverity.ERROR
            ))
        }
        
        if (scheme.delay < 0) {
            issues.add(AnimationIssue(
                code = "NEGATIVE_DELAY",
                message = "Animation delay must be positive: ${scheme.delay}",
                severity = AnimationSeverity.ERROR
            ))
        }
        
        // Check values razonables
        if (scheme.duration > 5000) {
            issues.add(AnimationIssue(
                code = "DURATION_TOO_LONG",
                message = "Animation duration too long: ${scheme.duration}ms",
                severity = AnimationSeverity.WARNING
            ))
        }
        
        if (scheme.delay > 5000) {
            issues.add(AnimationIssue(
                code = "DELAY_TOO_LONG",
                message = "Animation delay too long: ${scheme.delay}ms",
                severity = AnimationSeverity.WARNING
            ))
        }
        
        return AnimationValidationResult(
            isValid = issues.none { it.severity == AnimationSeverity.ERROR },
            issues = issues
        )
    }
}
```

### AnimationApplier

```kotlin
class AnimationApplier {
    
    @Composable
    fun Apply(scheme: MiniAppAnimationScheme?, content: @Composable () -> Unit) {
        val animation = scheme ?: MiniAppAnimationScheme.DEFAULT
        
        CompositionLocalProvider(
            LocalAnimation provides AnimationScheme(
                duration = animation.duration,
                easing = animation.easing,
                delay = animation.delay
            ),
            content = content
        )
    }
}

val LocalAnimation = staticCompositionLocalOf { AnimationScheme() }

data class AnimationScheme(
    val duration: Int = 300,
    val easing: String = "ease-in-out",
    val delay: Int = 0
)
```

### AnimationSchemeGenerator

```kotlin
class AnimationSchemeGenerator {
    
    fun generate(scheme: MiniAppAnimationScheme): AnimationScheme {
        return AnimationScheme(
            duration = scheme.duration,
            easing = scheme.easing,
            delay = scheme.delay
        )
    }
}
```

### Modelos data

```kotlin
data class MiniAppAnimationScheme(
    val duration: Int,
    val easing: String,
    val delay: Int
) {
    companion object {
        val DEFAULT = MiniAppAnimationScheme(
            duration = 300,
            easing = "ease-in-out",
            delay = 0
        )
    }
}

data class AnimationValidationResult(
    val isValid: Boolean,
    val issues: List<AnimationIssue>
)

data class AnimationIssue(
    val code: String,
    val message: String,
    val severity: AnimationSeverity
)

enum class AnimationSeverity {
    WARNING,
    ERROR
}
```

## UI integration

```kotlin
@Composable
fun AnimationScreen(
    viewModel: AnimationViewModel = koinViewModel()
) {
    val animations by viewModel.animations.collectAsState()
    
    LazyColumn {
        items(animations.entries.toList(), key = { it.key }) { (miniAppId, scheme) ->
            AnimationCard(
                miniAppId = miniAppId,
                scheme = scheme
            )
        }
    }
}
```

## Error handling

```kotlin
sealed class AnimationException(message: String) : Exception(message) {
    class InvalidAnimation(message: String) : AnimationException(message)
    class NegativeDuration(message: String) : AnimationException(message)
    class DurationTooLong(message: String) : AnimationException(message)
}
```

## Performance

### Objetivos

- **Loads:** < 10ms
- **Validation:** < 5ms
- **App:** < 5ms

### Optimizations

1. **animations cache** - animations in memory
2. **incremental validation** - validate only changes
3. **CompositionLocal** - propagation efficient

## Security

1. **values validation** - only values positivos
2. **size limit** - values < 5000ms
3. **valid easing** - only values predefinidos

## Next steps

1. Implement `MiniAppAnimation`
2. Implement `AnimationParser`
3. Implement `AnimationValidator`
4. Implement `AnimationApplier`
5. Implement `AnimationSchemeGenerator`
6. Tests unitarios
