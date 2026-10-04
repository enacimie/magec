# Diseño: MiniAppAnimation

## Visión general

El MiniAppAnimation es el componente que gestiona las animaciones de las mini-apps. Permite que las mini-apps definan animaciones personalizadas y las apliquen a sus componentes.

## Responsabilidades

1. **Cargar** animaciones desde mini-apps
2. **Validar** valores de animación
3. **Aplicar** animaciones a la UI
4. **Mantener** consistencia con el tema general

## Arquitectura

```
MiniAppAnimation
├── AnimationParser (parser de animaciones)
├── AnimationValidator (validador de animaciones)
├── AnimationApplier (aplicador de animaciones)
└── AnimationSchemeGenerator (esquema de animaciones)
```

## Flujo de animación

```
1. MiniAppAnimation.load(miniAppId)
   └── Leer theme.yaml
   └── AnimationParser.parse(yaml)
   └── Retornar MiniAppAnimationScheme
   
2. MiniAppAnimation.validate(scheme)
   └── AnimationValidator.validate(scheme)
       └── Verificar valores positivos
       └── Verificar valores razonables
       └── Retornar ValidationResult
   
3. MiniAppAnimation.apply(scheme)
   └── AnimationApplier.apply(scheme)
       └── Aplicar a componentes
```

## Componentes

### MiniAppAnimation

```kotlin
class MiniAppAnimation(
    private val parser: AnimationParser,
    private val validator: AnimationValidator,
    private val applier: AnimationApplier,
    private val schemeGenerator: AnimationSchemeGenerator
) {
    /**
     * Carga el esquema de animaciones de una mini-app.
     */
    suspend fun load(miniAppId: String): MiniAppAnimationScheme {
        return parser.parse(miniAppId)
    }
    
    /**
     * Valida un esquema de animaciones.
     */
    fun validate(scheme: MiniAppAnimationScheme): AnimationValidationResult {
        return validator.validate(scheme)
    }
    
    /**
     * Aplica un esquema de animaciones.
     */
    @Composable
    fun Apply(scheme: MiniAppAnimationScheme?, content: @Composable () -> Unit) {
        applier.Apply(scheme, content)
    }
    
    /**
     * Genera un esquema de animaciones.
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
        
        // Verificar valores positivos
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
        
        // Verificar valores razonables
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

### Modelos de datos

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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class AnimationException(message: String) : Exception(message) {
    class InvalidAnimation(message: String) : AnimationException(message)
    class NegativeDuration(message: String) : AnimationException(message)
    class DurationTooLong(message: String) : AnimationException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 10ms
- **Validación:** < 5ms
- **Aplicación:** < 5ms

### Optimizaciones

1. **Caché de animaciones** — animaciones en memoria
2. **Validación incremental** — validar solo cambios
3. **CompositionLocal** — propagación eficiente

## Seguridad

1. **Validación de valores** — solo valores positivos
2. **Límite de tamaño** — valores < 5000ms
3. **Easing válido** — solo valores predefinidos

## Próximos pasos

1. Implementar `MiniAppAnimation`
2. Implementar `AnimationParser`
3. Implementar `AnimationValidator`
4. Implementar `AnimationApplier`
5. Implementar `AnimationSchemeGenerator`
6. Tests unitarios
