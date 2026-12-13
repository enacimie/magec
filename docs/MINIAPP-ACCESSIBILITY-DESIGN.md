# Design: MiniAppAccessibility

## Overview

The MiniAppAccessibility component manages mini-app accessibility. It verifies that mini-apps meet WCAG accessibility standards and provides tools to improve accessibility.

## Responsibilities

1. **Check** accessibility of mini-apps
2. **Validate** colors contrast
3. **Check** touch sizes
4. **Manage** labels accessibility

## Architecture

```
MiniAppAccessibility
├── AccessibilityChecker (checker accessibility)
├── ContrastChecker (checker contrast)
├── TouchTargetChecker (sizes touch checker)
└── AccessibilityManager (manager accessibility)
```

## Flow accessibility

```
1. MiniAppAccessibility.check(miniApp)
   └── AccessibilityChecker.check(miniApp)
       └── Check colors contrast
       └── Check touch sizes
       └── Check labels
       └── Return AccessibilityResult
   
2. MiniAppAccessibility.validateContrast(color1, color2)
   └── ContrastChecker.validate(color1, color2)
       └── Compute ratio contrast
       └── Check WCAG AA/AAA
       └── Return Boolean
   
3. MiniAppAccessibility.validateTouchTarget(size)
   └── TouchTargetChecker.validate(size)
       └── Check size minimum (48dp)
       └── Return Boolean
```

## Components

### MiniAppAccessibility

```kotlin
class MiniAppAccessibility(
    private val checker: AccessibilityChecker,
    private val contrastChecker: ContrastChecker,
    private val touchTargetChecker: TouchTargetChecker,
    private val manager: AccessibilityManager
) {
    /**
     * Checks accessibility of the mini-app.
     */
    fun check(miniApp: MiniApp): AccessibilityResult {
        return checker.check(miniApp)
    }
    
    /**
     * Validates the contrast between dos colors.
     */
    fun validateContrast(color1: String, color2: String): Boolean {
        return contrastChecker.validate(color1, color2)
    }
    
    /**
     * Validates the touch size.
     */
    fun validateTouchTarget(size: Dp): Boolean {
        return touchTargetChecker.validate(size)
    }
    
    /**
     * Returns the accessibility state of the mini-app.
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
        
        // Check colors contrast
        val colorIssues = checkColorContrast(miniApp)
        issues.addAll(colorIssues)
        
        // Check touch sizes
        val touchTargetIssues = checkTouchTargets(miniApp)
        issues.addAll(touchTargetIssues)
        
        // Check labels
        val labelIssues = checkLabels(miniApp)
        issues.addAll(labelIssues)
        
        return AccessibilityResult(
            isAccessible = issues.none { it.severity == AccessibilitySeverity.ERROR },
            issues = issues
        )
    }
    
    private fun checkColorContrast(miniApp: MiniApp): List<AccessibilityIssue> {
        // Check colors contrast
        return emptyList()
    }
    
    private fun checkTouchTargets(miniApp: MiniApp): List<AccessibilityIssue> {
        // Check touch sizes
        return emptyList()
    }
    
    private fun checkLabels(miniApp: MiniApp): List<AccessibilityIssue> {
        // Check labels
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

### Modelos data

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

## UI integration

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

## Error handling

```kotlin
sealed class AccessibilityException(message: String) : Exception(message) {
    class CheckFailed(message: String) : AccessibilityException(message)
    class InvalidContrast(message: String) : AccessibilityException(message)
    class InvalidTouchTarget(message: String) : AccessibilityException(message)
}
```

## Performance

### Objetivos

- **Verification:** < 50ms
- **Contrast validation:** < 5ms
- **Touch target size validation:** < 1ms

### Optimizations

1. **results cache** - results in memory
2. **incremental validation** - validate only changes
3. **efficient computation** - contrast precalculado

## Security

1. **values validation** - only values valid
2. **WCAG AA** - minimum 4.5:1 contrast
3. **touch size** - minimum 48dp

## Next steps

1. Implement `MiniAppAccessibility`
2. Implement `AccessibilityChecker`
3. Implement `ContrastChecker`
4. Implement `TouchTargetChecker`
5. Implement `AccessibilityManager`
6. Tests unitarios
