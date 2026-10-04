# Diseño: MiniAppAccessibility

## Visión general

El MiniAppAccessibility es el componente que gestiona la accesibilidad de las mini-apps. Verifica que las mini-apps cumplan con los estándares de accesibilidad WCAG y proporciona herramientas para mejorar la accesibilidad.

## Responsabilidades

1. **Verificar** accesibilidad de mini-apps
2. **Validar** contraste de colores
3. **Comprobar** tamaños de toque
4. **Gestionar** etiquetas de accesibilidad

## Arquitectura

```
MiniAppAccessibility
├── AccessibilityChecker (verificador de accesibilidad)
├── ContrastChecker (verificador de contraste)
├── TouchTargetChecker (verificador de tamaños de toque)
└── AccessibilityManager (gestor de accesibilidad)
```

## Flujo de accesibilidad

```
1. MiniAppAccessibility.check(miniApp)
   └── AccessibilityChecker.check(miniApp)
       └── Verificar contraste de colores
       └── Verificar tamaños de toque
       └── Verificar etiquetas
       └── Retornar AccessibilityResult
   
2. MiniAppAccessibility.validateContrast(color1, color2)
   └── ContrastChecker.validate(color1, color2)
       └── Calcular ratio de contraste
       └── Verificar WCAG AA/AAA
       └── Retornar Boolean
   
3. MiniAppAccessibility.validateTouchTarget(size)
   └── TouchTargetChecker.validate(size)
       └── Verificar tamaño mínimo (48dp)
       └── Retornar Boolean
```

## Componentes

### MiniAppAccessibility

```kotlin
class MiniAppAccessibility(
    private val checker: AccessibilityChecker,
    private val contrastChecker: ContrastChecker,
    private val touchTargetChecker: TouchTargetChecker,
    private val manager: AccessibilityManager
) {
    /**
     * Verifica la accesibilidad de una mini-app.
     */
    fun check(miniApp: MiniApp): AccessibilityResult {
        return checker.check(miniApp)
    }
    
    /**
     * Valida el contraste entre dos colores.
     */
    fun validateContrast(color1: String, color2: String): Boolean {
        return contrastChecker.validate(color1, color2)
    }
    
    /**
     * Valida el tamaño de toque.
     */
    fun validateTouchTarget(size: Dp): Boolean {
        return touchTargetChecker.validate(size)
    }
    
    /**
     * Obtiene el estado de accesibilidad de una mini-app.
     */
    fun getAccessibilityStatus(miniAppId: String): AccessibilityStatus {
        return manager.getStatus(miniAppId)
    }
}
```

### AccessibilityChecker

```kotlin
class AccessibilityChecker {
    
    fun check(miniApp: MiniApp): AccessibilityResult {
        val issues = mutableListOf<AccessibilityIssue>()
        
        // Verificar contraste de colores
        val colorIssues = checkColorContrast(miniApp)
        issues.addAll(colorIssues)
        
        // Verificar tamaños de toque
        val touchTargetIssues = checkTouchTargets(miniApp)
        issues.addAll(touchTargetIssues)
        
        // Verificar etiquetas
        val labelIssues = checkLabels(miniApp)
        issues.addAll(labelIssues)
        
        return AccessibilityResult(
            isAccessible = issues.none { it.severity == AccessibilitySeverity.ERROR },
            issues = issues
        )
    }
    
    private fun checkColorContrast(miniApp: MiniApp): List<AccessibilityIssue> {
        // Verificar contraste de colores
        return emptyList()
    }
    
    private fun checkTouchTargets(miniApp: MiniApp): List<AccessibilityIssue> {
        // Verificar tamaños de toque
        return emptyList()
    }
    
    private fun checkLabels(miniApp: MiniApp): List<AccessibilityIssue> {
        // Verificar etiquetas
        return emptyList()
    }
}
```

### ContrastChecker

```kotlin
class ContrastChecker {
    
    fun validate(color1: String, color2: String): Boolean {
        val ratio = calculateContrastRatio(color1, color2)
        return ratio >= 4.5 // WCAG AA
    }
    
    fun calculateContrastRatio(color1: String, color2: String): Double {
        val luminance1 = relativeLuminance(parseColor(color1))
        val luminance2 = relativeLuminance(parseColor(color2))
        
        val lighter = maxOf(luminance1, luminance2)
        val darker = minOf(luminance1, luminance2)
        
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

### TouchTargetChecker

```kotlin
class TouchTargetChecker {
    
    fun validate(size: Dp): Boolean {
        return size >= 48.dp
    }
}
```

### AccessibilityManager

```kotlin
class AccessibilityManager(
    private val context: Context
) {
    private val statuses = mutableMapOf<String, AccessibilityStatus>()
    
    fun getStatus(miniAppId: String): AccessibilityStatus {
        return statuses[miniAppId] ?: AccessibilityStatus.UNKNOWN
    }
    
    fun setStatus(miniAppId: String, status: AccessibilityStatus) {
        statuses[miniAppId] = status
    }
    
    fun clear(miniAppId: String) {
        statuses.remove(miniAppId)
    }
}

data class AccessibilityStatus(
    val miniAppId: String,
    val status: AccessibilityStatusValue,
    val lastChecked: Long
)

enum class AccessibilityStatusValue {
    ACCESSIBLE,
    WARNING,
    ERROR,
    UNKNOWN
}
```

### Modelos de datos

```kotlin
data class AccessibilityResult(
    val isAccessible: Boolean,
    val issues: List<AccessibilityIssue>
)

data class AccessibilityIssue(
    val code: String,
    val message: String,
    val severity: AccessibilitySeverity
)

enum class AccessibilitySeverity {
    WARNING,
    ERROR
}
```

## Integración con UI

```kotlin
@Composable
fun AccessibilityScreen(
    viewModel: AccessibilityViewModel = koinViewModel()
) {
    val accessibilityStatus by viewModel.accessibilityStatus.collectAsState()
    
    LazyColumn {
        items(accessibilityStatus.entries.toList(), key = { it.key }) { (miniAppId, status) ->
            AccessibilityCard(
                miniAppId = miniAppId,
                status = status
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class AccessibilityException(message: String) : Exception(message) {
    class CheckFailed(message: String) : AccessibilityException(message)
    class InvalidContrast(message: String) : AccessibilityException(message)
    class InvalidTouchTarget(message: String) : AccessibilityException(message)
}
```

## Rendimiento

### Objetivos

- **Verificación:** < 50ms
- **Validación de contraste:** < 5ms
- **Validación de tamaño de toque:** < 1ms

### Optimizaciones

1. **Caché de resultados** — resultados en memoria
2. **Validación incremental** — validar solo cambios
3. **Cálculo eficiente** — contraste precalculado

## Seguridad

1. **Validación de valores** — solo valores válidos
2. **WCAG AA** — mínimo 4.5:1 de contraste
3. **Tamaño de toque** — mínimo 48dp

## Próximos pasos

1. Implementar `MiniAppAccessibility`
2. Implementar `AccessibilityChecker`
3. Implementar `ContrastChecker`
4. Implementar `TouchTargetChecker`
5. Implementar `AccessibilityManager`
6. Tests unitarios
