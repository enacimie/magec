# Diseño: MiniAppLink

## Visión general

El MiniAppLink es el componente que gestiona los enlaces de las mini-apps. Proporciona enlaces clicables con diferentes estilos y acciones.

## Responsabilidades

1. **Renderizar** enlaces definidos en YAML
2. **Gestionar** estilo de enlace
3. **Mostrar** enlaces con diferentes colores
4. **Notificar** cambios de enlace

## Arquitectura

```
MiniAppLink
├── LinkRenderer (renderizador de enlaces)
├── LinkStyleManager (gestor de estilos)
├── LinkActionManager (gestor de acciones)
└── LinkNotifier (notificador de enlaces)
```

## Flujo de enlace

```
1. MiniAppLink.render(text, config)
   └── LinkRenderer.render(text, config)
       └── Aplicar estilo
       └── Aplicar color
       └── Retornar LinkView
   
2. MiniAppLink.execute(url)
   └── LinkActionManager.execute(url)
       └── Abrir URL
       └── Navegar
       └── Personalizado
```

## Componentes

### MiniAppLink

```kotlin
class MiniAppLink(
    private val renderer: LinkRenderer,
    private val styleManager: LinkStyleManager,
    private val actionManager: LinkActionManager,
    private val notifier: LinkNotifier
) {
    /**
     * Renderiza un enlace.
     */
    @Composable
    fun Render(text: String, config: LinkConfig? = null) {
        renderer.Render(text, config)
    }
    
    /**
     * Ejecuta la acción del enlace.
     */
    fun execute(url: String) {
        actionManager.execute(url)
    }
    
    /**
     * Establece el estilo del enlace.
     */
    fun setStyle(style: LinkStyle) {
        styleManager.setStyle(style)
        notifier.notifyChanged(style)
    }
    
    /**
     * Obtiene el estilo del enlace.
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
            modifier = Modifier.clickable { /* Ejecutar acción */ }
        )
    }
    
    @Composable
    private fun ButtonLink(text: String, color: Color) {
        Button(
            onClick = { /* Ejecutar acción */ },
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
            onClick = { /* Ejecutar acción */ }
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
                // Abrir URL en navegador
            }
            url.startsWith("app://") -> {
                // Navegar dentro de la app
                val path = url.removePrefix("app://")
                navController.navigate(path)
            }
            else -> {
                // Navegar a ruta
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
        // Notificar cambio
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class LinkException(message: String) : Exception(message) {
    class InvalidUrl(message: String) : LinkException(message)
    class InvalidStyle(message: String) : LinkException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Ejecución:** < 10ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estilo** — estilo en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de URL** — URL válida
2. **Validación de estilo** — estilo válido
3. **Escape de HTML** — evitar XSS en texto

## Próximos pasos

1. Implementar `MiniAppLink`
2. Implementar `LinkRenderer`
3. Implementar `LinkStyleManager`
4. Implementar `LinkActionManager`
5. Implementar `LinkNotifier`
6. Tests unitarios
