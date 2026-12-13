# Design: MiniAppDivider

## Overview

The MiniAppDivider manages the divisores for mini-apps. It provides separadores visuales between content sections.

## Responsibilities

1. **Render** divisores defined in YAML
2. **Manage** divisor styles
3. **Show** divisores with labels
4. **Customize** per context

## Architecture

```
MiniAppDivider
├── DividerRenderer (divisore renderer)
├── DividerStyleManager (style manager)
└── DividerLabelManager (label manager)
```

## divisor Flow

```
1. MiniAppDivider.render(config)
   └── DividerRenderer.render(config)
       └── Apply style
       └── Show label if exists
       └── Return DividerView
```

## Components

### MiniAppDivider

```kotlin
class MiniAppDivider(
    private val renderer: DividerRenderer,
    private val styleManager: DividerStyleManager,
    private val labelManager: DividerLabelManager
) {
    /**
     * Renders a divisor.
     */
    @Composable
    fun Render(config: DividerConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Returns the divisor style.
     */
    fun getStyle(config: DividerConfig?): DividerStyle {
        return styleManager.getStyle(config)
    }
    
    /**
     * Returns the divisor label.
     */
    fun getLabel(config: DividerConfig?): String? {
        return labelManager.getLabel(config)
    }
}

data class DividerConfig(
    val thickness: Dp = 1.dp,
    val color: Color? = null,
    val indent: Dp = 0.dp,
    val endIndent: Dp = 0.dp,
    val label: String? = null
)

enum class DividerStyle {
    HORIZONTAL,
    VERTICAL
}
```

### DividerRenderer

```kotlin
class DividerRenderer {
    
    @Composable
    fun Render(config: DividerConfig?) {
        val thickness = config?.thickness ?: 1.dp
        val color = config?.color ?: MaterialTheme.colorScheme.outlineVariant
        val indent = config?.indent ?: 0.dp
        val endIndent = config?.endIndent ?: 0.dp
        val label = config?.label
        
        if (label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = indent),
                    thickness = thickness,
                    color = color
                )
                
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                
                HorizontalDivider(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = endIndent),
                    thickness = thickness,
                    color = color
                )
            }
        } else {
            HorizontalDivider(
                modifier = Modifier.padding(start = indent, end = endIndent),
                thickness = thickness,
                color = color
            )
        }
    }
}
```

### DividerStyleManager

```kotlin
class DividerStyleManager {
    
    fun getStyle(config: DividerConfig?): DividerStyle {
        return DividerStyle.HORIZONTAL
    }
}
```

### DividerLabelManager

```kotlin
class DividerLabelManager {
    
    fun getLabel(config: DividerConfig?): String? {
        return config?.label
    }
}
```

## UI integration

```kotlin
@Composable
fun DividerScreen(
    viewModel: DividerViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppDivider.Render(config)
}
```

## Error handling

```kotlin
sealed class DividerException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : DividerException(message)
    class RenderFailed(message: String) : DividerException(message)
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
2. **HTML escape** - avoid XSS in labels

## Next steps

1. Implement `MiniAppDivider`
2. Implement `DividerRenderer`
3. Implement `DividerStyleManager`
4. Implement `DividerLabelManager`
5. Tests unitarios
