# Diseño: MiniAppText

## Visión general

El MiniAppText es el componente que gestiona los textos de las mini-apps. Proporciona renderizado de texto con diferentes estilos y alineaciones.

## Responsabilidades

1. **Renderizar** textos definidos en YAML
2. **Gestionar** estilo de texto
3. **Mostrar** texto con diferentes colores
4. **Notificar** cambios de texto

## Arquitectura

```
MiniAppText
├── TextRenderer (renderizador de textos)
├── TextStyleManager (gestor de estilos)
├── TextColorManager (gestor de colores)
└── TextNotifier (notificador de textos)
```

## Flujo de texto

```
1. MiniAppText.render(content, config)
   └── TextRenderer.render(content, config)
       └── Aplicar estilo
       └── Aplicar color
       └── Retornar TextView
   
2. MiniAppText.setStyle(style)
   └── TextStyleManager.setStyle(style)
       └── Establecer estilo
       └── Notificar cambio
```

## Componentes

### MiniAppText

```kotlin
class MiniAppText(
    private val renderer: TextRenderer,
    private val styleManager: TextStyleManager,
    private val colorManager: TextColorManager,
    private val notifier: TextNotifier
) {
    /**
     * Renderiza un texto.
     */
    @Composable
    fun Render(content: String, config: TextConfig? = null) {
        renderer.Render(content, config)
    }
    
    /**
     * Establece el estilo del texto.
     */
    fun setStyle(style: TextStyle) {
        styleManager.setStyle(style)
        notifier.notifyChanged(style)
    }
    
    /**
     * Obtiene el estilo del texto.
     */
    fun getStyle(): TextStyle {
        return styleManager.getStyle()
    }
    
    /**
     * Establece el color del texto.
     */
    fun setColor(color: Color) {
        colorManager.setColor(color)
        notifier.notifyChanged(color)
    }
    
    /**
     * Obtiene el color del texto.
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
        // Notificar cambio
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class TextException(message: String) : Exception(message) {
    class InvalidStyle(message: String) : TextException(message)
    class InvalidColor(message: String) : TextException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Cambio de estilo:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estilo** — estilo en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de estilo** — estilo válido
2. **Validación de color** — color válido
3. **Escape de HTML** — evitar XSS en contenido

## Próximos pasos

1. Implementar `MiniAppText`
2. Implementar `TextRenderer`
3. Implementar `TextStyleManager`
4. Implementar `TextColorManager`
5. Implementar `TextNotifier`
6. Tests unitarios
