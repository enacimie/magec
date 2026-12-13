# Design: MiniAppSpacer

## Overview

The MiniAppSpacer manages the espaciadores for mini-apps. It provides espacio empty between the UI elements.

## Responsibilities

1. **Render** espaciadores defined in YAML
2. **Manage** espaciador size
3. **Show** espaciadores with styles
4. **Customize** per context

## Architecture

```
MiniAppSpacer
├── SpacerRenderer (espaciadore renderer)
├── SpacerSizeManager (size manager)
└── SpacerStyleManager (style manager)
```

## espaciador Flow

```
1. MiniAppSpacer.render(config)
   └── SpacerRenderer.render(config)
       └── Apply size
       └── Apply style
       └── Return SpacerView
```

## Components

### MiniAppSpacer

```kotlin
class MiniAppSpacer(
    private val renderer: SpacerRenderer,
    private val sizeManager: SpacerSizeManager,
    private val styleManager: SpacerStyleManager
) {
    /**
     * Renders an espaciador.
     */
    @Composable
    fun Render(config: SpacerConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Returns the espaciador size.
     */
    fun getSize(config: SpacerConfig?): Dp {
        return sizeManager.getSize(config)
    }
    
    /**
     * Returns the espaciador style.
     */
    fun getStyle(config: SpacerConfig?): SpacerStyle {
        return styleManager.getStyle(config)
    }
}

data class SpacerConfig(
    val width: Dp? = null,
    val height: Dp? = null,
    val size: SpacerSize = SpacerSize.MEDIUM
)

enum class SpacerSize {
    XS,
    SM,
    MD,
    LG,
    XL
}

enum class SpacerStyle {
    HORIZONTAL,
    VERTICAL,
    BOTH
}
```

### SpacerRenderer

```kotlin
class SpacerRenderer {
    
    @Composable
    fun Render(config: SpacerConfig?) {
        val width = config?.width ?: getSize(config?.size ?: SpacerSize.MEDIUM)
        val height = config?.height ?: getSize(config?.size ?: SpacerSize.MEDIUM)
        
        Spacer(
            modifier = Modifier
                .width(width)
                .height(height)
        )
    }
    
    private fun getSize(size: SpacerSize): Dp {
        return when (size) {
            SpacerSize.XS -> 4.dp
            SpacerSize.SM -> 8.dp
            SpacerSize.MD -> 16.dp
            SpacerSize.LG -> 24.dp
            SpacerSize.XL -> 32.dp
        }
    }
}
```

### SpacerSizeManager

```kotlin
class SpacerSizeManager {
    
    fun getSize(config: SpacerConfig?): Dp {
        return config?.height ?: 16.dp
    }
}
```

### SpacerStyleManager

```kotlin
class SpacerStyleManager {
    
    fun getStyle(config: SpacerConfig?): SpacerStyle {
        return SpacerStyle.BOTH
    }
}
```

## UI integration

```kotlin
@Composable
fun SpacerScreen(
    viewModel: SpacerViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppSpacer.Render(config)
}
```

## Error handling

```kotlin
sealed class SpacerException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : SpacerException(message)
    class RenderFailed(message: String) : SpacerException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms

### Optimizations

1. **Cache of configuration** - configuration in memory
2. **efficient rendering** - render only changes

## Security

1. **Validation of configuration** - configuration valid
2. **valid size** - size >= 0

## Next steps

1. Implement `MiniAppSpacer`
2. Implement `SpacerRenderer`
3. Implement `SpacerSizeManager`
4. Implement `SpacerStyleManager`
5. Tests unitarios
