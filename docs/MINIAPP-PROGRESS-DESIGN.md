# Design: MiniAppProgress

## Overview

The MiniAppProgress manages the progress indicators for mini-apps. It provides progress bars lineales and circulares.

## Responsibilities

1. **Render** progress indicators defined in YAML
2. **Manage** progress values
3. **Show** progress with labels
4. **Notify** progress changes

## Architecture

```
MiniAppProgress
├── ProgressRenderer (progres renderer)
├── ProgressState (progres state)
├── ProgressCalculator (progress calculador)
└── ProgressNotifier (progres notifier)
```

## progress Flow

```
1. MiniAppProgress.render(config)
   └── ProgressRenderer.render(config)
       └── Show progress
       └── Apply style
       └── Return ProgressView
   
2. MiniAppProgress.setProgress(value)
   └── ProgressState.setProgress(value)
       └── Set value
       └── Notify change
```

## Components

### MiniAppProgress

```kotlin
class MiniAppProgress(
    private val renderer: ProgressRenderer,
    private val state: ProgressState,
    private val calculator: ProgressCalculator,
    private val notifier: ProgressNotifier
) {
    /**
     * Renders a progress indicator.
     */
    @Composable
    fun Render(config: ProgressConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Sets the progress value.
     */
    fun setProgress(value: Float) {
        state.setProgress(value)
        notifier.notifyChanged(value)
    }
    
    /**
     * Returns the progress value.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Computes the progress porcentaje.
     */
    fun calculatePercentage(current: Float, total: Float): Float {
        return calculator.calculatePercentage(current, total)
    }
    
    /**
     * Checks if the progress is complete.
     */
    fun isComplete(): Boolean {
        return state.getProgress() >= 1f
    }
}

data class ProgressConfig(
    val type: ProgressType = ProgressType.LINEAR,
    val showLabel: Boolean = true,
    val color: Color? = null
)

enum class ProgressType {
    LINEAR,
    CIRCULAR
}
```

### ProgressRenderer

```kotlin
class ProgressRenderer {
    
    @Composable
    fun Render(config: ProgressConfig?) {
        when (config?.type) {
            ProgressType.LINEAR -> LinearProgress(config)
            ProgressType.CIRCULAR -> CircularProgress(config)
            null -> LinearProgress(ProgressConfig())
        }
    }
    
    @Composable
    private fun LinearProgress(config: ProgressConfig?) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            LinearProgressIndicator(
                progress = { 0.5f },
                modifier = Modifier.fillMaxWidth(),
                color = config?.color ?: MaterialTheme.colorScheme.primary
            )
            
            if (config?.showLabel == true) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "50%",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
    
    @Composable
    private fun CircularProgress(config: ProgressConfig?) {
        Box(
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { 0.5f },
                color = config?.color ?: MaterialTheme.colorScheme.primary
            )
            
            if (config?.showLabel == true) {
                Text(
                    text = "50%",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
```

### ProgressState

```kotlin
class ProgressState {
    private var progress: Float = 0f
    
    fun setProgress(progress: Float) {
        this.progress = progress.coerceIn(0f, 1f)
    }
    
    fun getProgress(): Float {
        return progress
    }
    
    fun clear() {
        progress = 0f
    }
}
```

### ProgressCalculator

```kotlin
class ProgressCalculator {
    
    fun calculatePercentage(current: Float, total: Float): Float {
        return if (total > 0) (current / total).coerceIn(0f, 1f) else 0f
    }
}
```

### ProgressNotifier

```kotlin
class ProgressNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notify progress change
    }
}
```

## UI integration

```kotlin
@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppProgress.Render(config)
}
```

## Error handling

```kotlin
sealed class ProgressException(message: String) : Exception(message) {
    class InvalidValue(message: String) : ProgressException(message)
    class Overflow(message: String) : ProgressException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Update:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **value validation** - value between 0 and 1
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppProgress`
2. Implement `ProgressRenderer`
3. Implement `ProgressState`
4. Implement `ProgressCalculator`
5. Implement `ProgressNotifier`
6. Tests unitarios
