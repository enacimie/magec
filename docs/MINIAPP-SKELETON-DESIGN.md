# Design: MiniAppSkeleton

## Overview

The MiniAppSkeleton manages the skeletons for mini-apps. It provides placeholders animated while to loads the content.

## Responsibilities

1. **Render** skeletons defined in YAML
2. **Manage** skeletons animation
3. **Show** skeletons with different shapes
4. **Notify** changes skeleton

## Architecture

```
MiniAppSkeleton
├── SkeletonRenderer (skeleton renderer)
├── SkeletonState (state skeleton)
├── SkeletonAnimationManager (animation manager)
└── SkeletonNotifier (skeleton notifier)
```

## Flow skeleton

```
1. MiniAppSkeleton.render(config)
   └── SkeletonRenderer.render(config)
       └── Show skeleton
       └── Apply animation
       └── Return SkeletonView
   
2. MiniAppSkeleton.show()
   └── SkeletonState.show()
       └── Show skeleton
       └── Start animation
   
3. MiniAppSkeleton.hide()
   └── SkeletonState.hide()
       └── Ocultar skeleton
       └── Stop animation
```

## Components

### MiniAppSkeleton

```kotlin
class MiniAppSkeleton(
    private val renderer: SkeletonRenderer,
    private val state: SkeletonState,
    private val animationManager: SkeletonAnimationManager,
    private val notifier: SkeletonNotifier
) {
    /**
     * Renders a skeleton.
     */
    @Composable
    fun Render(config: SkeletonConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Reveals the skeleton.
     */
    fun show() {
        state.show()
        animationManager.start()
        notifier.notifyShown()
    }
    
    /**
     * Oculta the skeleton.
     */
    fun hide() {
        state.hide()
        animationManager.stop()
        notifier.notifyHidden()
    }
    
    /**
     * Checks if the skeleton is visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}

data class SkeletonConfig(
    val shape: SkeletonShape = SkeletonShape.RECTANGLE,
    val width: Dp? = null,
    val height: Dp? = null,
    val cornerRadius: Dp = 4.dp
)

enum class SkeletonShape {
    RECTANGLE,
    CIRCLE,
    TEXT
}
```

### SkeletonRenderer

```kotlin
class SkeletonRenderer {
    
    @Composable
    fun Render(config: SkeletonConfig?) {
        val shape = config?.shape ?: SkeletonShape.RECTANGLE
        val width = config?.width ?: 100.dp
        val height = config?.height ?: 20.dp
        val cornerRadius = config?.cornerRadius ?: 4.dp
        
        when (shape) {
            SkeletonShape.RECTANGLE -> RectangleSkeleton(width, height, cornerRadius)
            SkeletonShape.CIRCLE -> CircleSkeleton(width)
            SkeletonShape.TEXT -> TextSkeleton(width, height)
        }
    }
    
    @Composable
    private fun RectangleSkeleton(width: Dp, height: Dp, cornerRadius: Dp) {
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    }
    
    @Composable
    private fun CircleSkeleton(size: Dp) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    }
    
    @Composable
    private fun TextSkeleton(width: Dp, height: Dp) {
        Column {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(height)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
```

### SkeletonState

```kotlin
class SkeletonState {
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

### SkeletonAnimationManager

```kotlin
class SkeletonAnimationManager {
    
    fun start() {
        // Start animation skeleton
    }
    
    fun stop() {
        // Stop animation skeleton
    }
}
```

### SkeletonNotifier

```kotlin
class SkeletonNotifier {
    
    fun notifyShown() {
        // Notify that the skeleton appeared
    }
    
    fun notifyHidden() {
        // Notify that the skeleton disappeared
    }
}
```

## UI integration

```kotlin
@Composable
fun SkeletonScreen(
    viewModel: SkeletonViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible) {
        MiniAppSkeleton.Render(config)
    }
}
```

## Error handling

```kotlin
sealed class SkeletonException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : SkeletonException(message)
    class AnimationFailed(message: String) : SkeletonException(message)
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

1. Implement `MiniAppSkeleton`
2. Implement `SkeletonRenderer`
3. Implement `SkeletonState`
4. Implement `SkeletonAnimationManager`
5. Implement `SkeletonNotifier`
6. Tests unitarios
