# Design: MiniAppText

## Overview

The MiniAppText manages the texts for mini-apps. It provides text rendered with different styles and alignments.

## Responsibilities

1. **Render** texts defined in YAML
2. **Manage** text style
3. **Show** text with different colors
4. **Notify** text changes

## Architecture

```
MiniAppText
├── TextRenderer (text renderer)
├── TextStyleManager (style manager)
├── TextColorManager (color manager)
└── TextNotifier (text notifier)
```

## text Flow

```
1. MiniAppText.render(content, config)
   └── TextRenderer.render(content, config)
       └── Apply style
       └── Apply color
       └── Return TextView
   
2. MiniAppText.setStyle(style)
   └── TextStyleManager.setStyle(style)
       └── Set style
       └── Notify change
```

## Components

### MiniAppText

```kotlin
class MiniAppText(
    private val renderer: TextRenderer,
    private val styleManager: TextStyleManager,
    private val colorManager: TextColorManager,
    private val notifier: TextNotifier
) {
    /**
     * Renders a text.
     */
    @Composable
    fun Render(content: String, config: TextConfig? = null) {
        renderer.Render(content, config)
    }
    
    /**
     * Sets the text style.
     */
    fun setStyle(style: TextStyle) {
        styleManager.setStyle(style)
        notifier.notifyChanged(style)
    }
    
    /**
     * Returns the text style.
     */
    fun getStyle(): TextStyle {
        return styleManager.getStyle()
    }
    
    /**
     * Sets text color.
     */
    fun setColor(color: Color) {
        colorManager.setColor(color)
        notifier.notifyChanged(color)
    }
    
    /**
     * Returns text color.
     */
    fun getColor(): Color {
        return colorManager.getColor()
    }
}

data class TextConfig(
    val style: TextStyle = TextStyle.BODY,
    val color: Color? = null,
    val textAlign: TextAlign? = null,
    val maxLines: Int = Int.MAX_VALUE,
    val overflow: TextOverflow = TextOverflow.Clip
)

enum class TextStyle {
    DISPLAY_LARGE,
    DISPLAY_MEDIUM,
    DISPLAY_SMALL,
    HEADLINE_LARGE,
    HEADLINE_MEDIUM,
    HEADLINE_SMALL,
    TITLE_LARGE,
    TITLE_MEDIUM,
    TITLE_SMALL,
    BODY_LARGE,
    BODY_MEDIUM,
    BODY_SMALL,
    LABEL_LARGE,
    LABEL_MEDIUM,
    LABEL_SMALL
}
```

### TextRenderer

```kotlin
class TextRenderer {
    
    @Composable
    fun Render(content: String, config: TextConfig?) {
        val style = config?.style ?: TextStyle.BODY
        val color = config?.color ?: MaterialTheme.colorScheme.onSurface
        val textAlign = config?.textAlign
        val maxLines = config?.maxLines ?: Int.MAX_VALUE
        val overflow = config?.overflow ?: TextOverflow.Clip
        
        Text(
            text = content,
            style = getTextStyle(style),
            color = color,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow
        )
    }
    
    private fun getTextStyle(style: TextStyle): androidx.compose.ui.text.TextStyle {
        return when (style) {
            TextStyle.DISPLAY_LARGE -> MaterialTheme.typography.displayLarge
            TextStyle.DISPLAY_MEDIUM -> MaterialTheme.typography.displayMedium
            TextStyle.DISPLAY_SMALL -> MaterialTheme.typography.displaySmall
            TextStyle.HEADLINE_LARGE -> MaterialTheme.typography.headlineLarge
            TextStyle.HEADLINE_MEDIUM -> MaterialTheme.typography.headlineMedium
            TextStyle.HEADLINE_SMALL -> MaterialTheme.typography.headlineSmall
            TextStyle.TITLE_LARGE -> MaterialTheme.typography.titleLarge
            TextStyle.TITLE_MEDIUM -> MaterialTheme.typography.titleMedium
            TextStyle.TITLE_SMALL -> MaterialTheme.typography.titleSmall
            TextStyle.BODY_LARGE -> MaterialTheme.typography.bodyLarge
            TextStyle.BODY_MEDIUM -> MaterialTheme.typography.bodyMedium
            TextStyle.BODY_SMALL -> MaterialTheme.typography.bodySmall
            TextStyle.LABEL_LARGE -> MaterialTheme.typography.labelLarge
            TextStyle.LABEL_MEDIUM -> MaterialTheme.typography.labelMedium
            TextStyle.LABEL_SMALL -> MaterialTheme.typography.labelSmall
        }
    }
}
```

### TextStyleManager

```kotlin
class TextStyleManager {
    private var style = TextStyle.BODY
    
    fun setStyle(style: TextStyle) {
        this.style = style
    }
    
    fun getStyle(): TextStyle {
        return style
    }
}
```

### TextColorManager

```kotlin
class TextColorManager {
    private var color = MaterialTheme.colorScheme.onSurface
    
    fun setColor(color: Color) {
        this.color = color
    }
    
    fun getColor(): Color {
        return color
    }
}
```

### TextNotifier

```kotlin
class TextNotifier {
    
    fun notifyChanged(value: Any) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun TextScreen(
    viewModel: TextViewModel = koinViewModel()
) {
    val texts by viewModel.texts.collectAsState()
    
    Column {
        texts.forEach { text ->
            MiniAppText.Render(text.content)
        }
    }
}
```

## Error handling

```kotlin
sealed class TextException(message: String) : Exception(message) {
    class InvalidStyle(message: String) : TextException(message)
    class InvalidColor(message: String) : TextException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **style change:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **style cache** - style in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **style validation** - style valid
2. **color validation** - color valid
3. **HTML escape** - avoid XSS in content

## Next steps

1. Implement `MiniAppText`
2. Implement `TextRenderer`
3. Implement `TextStyleManager`
4. Implement `TextColorManager`
5. Implement `TextNotifier`
6. Tests unitarios
