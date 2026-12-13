# Design: MiniAppShimmer

## Overview

The MiniAppShimmer manages the efectos shimmer for mini-apps. It provides brillo animations for indicar loads.

## Responsibilities

1. **Render** efectos shimmer defined in YAML
2. **Manage** animation shimmer
3. **Show** shimmer with different colors
4. **Notify** changes shimmer

## Architecture

```
MiniAppShimmer
├── ShimmerRenderer (renderer shimmer)
├── ShimmerState (state shimmer)
├── ShimmerAnimationManager (animation manager)
└── ShimmerNotifier (notifier shimmer)
```

## Flow shimmer

```
1. MiniAppShimmer.render(config)
   └── ShimmerRenderer.render(config)
       └── Show shimmer
       └── Apply animation
       └── Return ShimmerView
   
2. MiniAppShimmer.show()
   └── ShimmerState.show()
       └── Show shimmer
       └── Start animation
   
3. MiniAppShimmer.hide()
   └── ShimmerState.hide()
       └── Ocultar shimmer
       └── Stop animation
```

## Components

### MiniAppShimmer

```kotlin
class MiniAppShimmer(
    private val renderer: ShimmerRenderer,
    private val state: ShimmerState,
    private val animationManager: ShimmerAnimationManager,
    private val notifier: ShimmerNotifier
) {
    /**
     * Renders an efecto shimmer.
     */
    @Composable
    fun Render(config: ShimmerConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Reveals the shimmer.
     */
    fun show() {
        state.show()
        animationManager.start()
        notifier.notifyShown()
    }
    
    /**
     * Oculta the shimmer.
     */
    fun hide() {
        state.hide()
        animationManager.stop()
        notifier.notifyHidden()
    }
    
    /**
     * Checks if the shimmer is visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}

data class ShimmerConfig(
    val width: Dp? = null,
    val height: Dp? = null,
    val cornerRadius: Dp = 4.dp,
    val baseColor: Color = Color.LightGray,
    val highlightColor: Color = Color.White
)
```

### ShimmerRenderer

```kotlin
class ShimmerRenderer {
    
    @Composable
    fun Render(config: ShimmerConfig?) {
        val width = config?.width ?: 100.dp
        val height = config?.height ?: 20.dp
        val cornerRadius = config?.cornerRadius ?: 4.dp
        val baseColor = config?.baseColor ?: Color.LightGray
        val highlightColor = config?.highlightColor ?: Color.White
        
        val shimmerColors = listOf(
            baseColor,
            highlightColor,
            baseColor
        )
        
        val transition = rememberInfiniteTransition(label = "shimmer")
        val translateAnim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer"
        )
        
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    brush = Brush.linearGradient(
                        colors = shimmerColors,
                        start = Offset(translateAnim, 0f),
                        end = Offset(translateAnim + 500f, 0f)
                    )
                )
        )
    }
}
```

### ShimmerState

```kotlin
class ShimmerState {
    private var isVisible = false
    
    fun show() {
        isVisible = true
    }
    
    fun hide() {
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
}
```

### ShimmerAnimationManager

```kotlin
class ShimmerAnimationManager {
    
    fun start() {
        // Start animation shimmer
    }
    
    fun stop() {
        // Stop animation shimmer
    }
}
```

### ShimmerNotifier

```kotlin
class ShimmerNotifier {
    
    fun notifyShown() {
        // Notify that the shimmer appeared
    }
    
    fun notifyHidden() {
        // Notify that the shimmer disappeared
    }
}
```

## UI integration

```kotlin
@Composable
fun ShimmerScreen(
    viewModel: ShimmerViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible) {
        MiniAppShimmer.Render(config)
    }
}
```

## Error handling

```kotlin
sealed class ShimmerException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : ShimmerException(message)
    class AnimationFailed(message: String) : ShimmerException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Animation:** 60fps
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient animation** - animation optimized
3. **conditional rendering** - only render if is visible

## Security

1. **Validation of configuration** - configuration valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppShimmer`
2. Implement `ShimmerRenderer`
3. Implement `ShimmerState`
4. Implement `ShimmerAnimationManager`
5. Implement `ShimmerNotifier`
6. Tests unitarios
