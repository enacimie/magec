# Design: MiniAppLink

## Overview

The MiniAppLink manages the enlaces for mini-apps. It provides enlaces clicables with different styles and actions.

## Responsibilities

1. **Render** enlaces defined in YAML
2. **Manage** enlace style
3. **Show** enlaces with different colors
4. **Notify** enlace changes

## Architecture

```
MiniAppLink
├── LinkRenderer (enlace renderer)
├── LinkStyleManager (style manager)
├── LinkActionManager (manager actions)
└── LinkNotifier (enlace notifier)
```

## enlace Flow

```
1. MiniAppLink.render(text, config)
   └── LinkRenderer.render(text, config)
       └── Apply style
       └── Apply color
       └── Return LinkView
   
2. MiniAppLink.execute(url)
   └── LinkActionManager.execute(url)
       └── Open URL
       └── Navigate
       └── Custom
```

## Components

### MiniAppLink

```kotlin
class MiniAppLink(
    private val renderer: LinkRenderer,
    private val styleManager: LinkStyleManager,
    private val actionManager: LinkActionManager,
    private val notifier: LinkNotifier
) {
    /**
     * Renders an enlace.
     */
    @Composable
    fun Render(text: String, config: LinkConfig? = null) {
        renderer.Render(text, config)
    }
    
    /**
     * Runs the enlace action.
     */
    fun execute(url: String) {
        actionManager.execute(url)
    }
    
    /**
     * Sets the enlace style.
     */
    fun setStyle(style: LinkStyle) {
        styleManager.setStyle(style)
        notifier.notifyChanged(style)
    }
    
    /**
     * Returns the enlace style.
     */
    fun getStyle(): LinkStyle {
        return styleManager.getStyle()
    }
}

data class LinkConfig(
    val style: LinkStyle = LinkStyle.TEXT,
    val color: Color? = null,
    val underline: Boolean = true
)

enum class LinkStyle {
    TEXT,
    BUTTON,
    OUTLINED
}
```

### LinkRenderer

```kotlin
class LinkRenderer {
    
    @Composable
    fun Render(text: String, config: LinkConfig?) {
        val style = config?.style ?: LinkStyle.TEXT
        val color = config?.color ?: MaterialTheme.colorScheme.primary
        val underline = config?.underline ?: true
        
        when (style) {
            LinkStyle.TEXT -> TextLink(text, color, underline)
            LinkStyle.BUTTON -> ButtonLink(text, color)
            LinkStyle.OUTLINED -> OutlinedLink(text, color)
        }
    }
    
    @Composable
    private fun TextLink(text: String, color: Color, underline: Boolean) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                textDecoration = if (underline) TextDecoration.Underline else TextDecoration.None
            ),
            color = color,
            modifier = Modifier.clickable { /* Run action */ }
        )
    }
    
    @Composable
    private fun ButtonLink(text: String, color: Color) {
        Button(
            onClick = { /* Run action */ },
            colors = ButtonDefaults.buttonColors(
                containerColor = color
            )
        ) {
            Text(text)
        }
    }
    
    @Composable
    private fun OutlinedLink(text: String, color: Color) {
        OutlinedButton(
            onClick = { /* Run action */ }
        ) {
            Text(
                text = text,
                color = color
            )
        }
    }
}
```

### LinkStyleManager

```kotlin
class LinkStyleManager {
    private var style = LinkStyle.TEXT
    
    fun setStyle(style: LinkStyle) {
        this.style = style
    }
    
    fun getStyle(): LinkStyle {
        return style
    }
}
```

### LinkActionManager

```kotlin
class LinkActionManager(
    private val navController: NavController
) {
    fun execute(url: String) {
        when {
            url.startsWith("http://") || url.startsWith("https://") -> {
                // Open URL in navegador
            }
            url.startsWith("app://") -> {
                // Navigate the app internally
                val path = url.removePrefix("app://")
                navController.navigate(path)
            }
            else -> {
                // Navigate to ruta
                navController.navigate(url)
            }
        }
    }
}
```

### LinkNotifier

```kotlin
class LinkNotifier {
    
    fun notifyChanged(value: Any) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun LinkScreen(
    viewModel: LinkViewModel = koinViewModel()
) {
    val links by viewModel.links.collectAsState()
    
    Column {
        links.forEach { link ->
            MiniAppLink.Render(link.text)
        }
    }
}
```

## Error handling

```kotlin
sealed class LinkException(message: String) : Exception(message) {
    class InvalidUrl(message: String) : LinkException(message)
    class InvalidStyle(message: String) : LinkException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Execution:** < 10ms
- **Notification:** < 1ms

### Optimizations

1. **style cache** - style in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **URL validation** - URL valid
2. **style validation** - style valid
3. **HTML escape** - avoid XSS in text

## Next steps

1. Implement `MiniAppLink`
2. Implement `LinkRenderer`
3. Implement `LinkStyleManager`
4. Implement `LinkActionManager`
5. Implement `LinkNotifier`
6. Tests unitarios
