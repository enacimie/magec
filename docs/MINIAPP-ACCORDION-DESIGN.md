# Diseño: MiniAppAccordion

## Visión general

El MiniAppAccordion es el componente que gestiona los acordeones de las mini-apps. Proporciona secciones expandibles con animaciones suaves.

## Responsabilidades

1. **Renderizar** acordeones definidos en YAML
2. **Gestionar** expansión de secciones
3. **Mostrar** iconos de expansión
4. **Notificar** cambios de expansión

## Arquitectura

```
MiniAppAccordion
├── AccordionRenderer (renderizador de acordeones)
├── AccordionState (estado de acordeón)
├── AccordionAnimationManager (gestor de animación)
└── AccordionNotifier (notificador de acordeones)
```

## Flujo de acordeón

```
1. MiniAppAccordion.render(items, config)
   └── AccordionRenderer.render(items, config)
       └── Mostrar acordeón
       └── Configurar animación
       └── Retornar AccordionView
   
2. MiniAppAccordion.expand(index)
   └── AccordionState.expand(index)
       └── Expandir sección
       └── Notificar cambio
   
3. MiniAppAccordion.collapse(index)
   └── AccordionState.collapse(index)
       └── Colapsar sección
       └── Notificar cambio
```

## Componentes

### MiniAppAccordion

```kotlin
class MiniAppAccordion(
    private val renderer: AccordionRenderer,
    private val state: AccordionState,
    private val animationManager: AccordionAnimationManager,
    private val notifier: AccordionNotifier
) {
    /**
     * Renderiza un acordeón.
     */
    @Composable
    fun Render(items: List<AccordionItem>, config: AccordionConfig? = null) {
        renderer.Render(items, config)
    }
    
    /**
     * Expande una sección.
     */
    fun expand(index: Int) {
        state.expand(index)
        animationManager.expand(index)
        notifier.notifyExpanded(index)
    }
    
    /**
     * Colapsa una sección.
     */
    fun collapse(index: Int) {
        state.collapse(index)
        animationManager.collapse(index)
        notifier.notifyCollapsed(index)
    }
    
    /**
     * Alterna una sección.
     */
    fun toggle(index: Int) {
        if (state.isExpanded(index)) {
            collapse(index)
        } else {
            expand(index)
        }
    }
    
    /**
     * Verifica si una sección está expandida.
     */
    fun isExpanded(index: Int): Boolean {
        return state.isExpanded(index)
    }
}

data class AccordionItem(
    val title: String,
    val content: String,
    val icon: String? = null
)

data class AccordionConfig(
    val allowMultiple: Boolean = false,
    val animationDuration: Int = 300
)
```

### AccordionRenderer

```kotlin
class AccordionRenderer {
    
    @Composable
    fun Render(items: List<AccordionItem>, config: AccordionConfig?) {
        Column {
            items.forEachIndexed { index, item ->
                AccordionSection(
                    item = item,
                    isExpanded = false,
                    onToggle = { /* Alternar */ }
                )
            }
        }
    }
    
    @Composable
    private fun AccordionSection(
        item: AccordionItem,
        isExpanded: Boolean,
        onToggle: () -> Unit
    ) {
        Column {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icono
                item.icon?.let { iconName ->
                    Icon(
                        imageVector = getIcon(iconName),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                
                // Título
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                
                // Icono de expansión
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand"
                )
            }
            
            // Contenido
            if (isExpanded) {
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                )
            }
            
            // Divider
            HorizontalDivider()
        }
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "info" -> Icons.Default.Info
            "warning" -> Icons.Default.Warning
            "error" -> Icons.Default.Error
            else -> Icons.Default.Info
        }
    }
}
```

### AccordionState

```kotlin
class AccordionState {
    private val expandedIndices = mutableSetOf<Int>()
    
    fun expand(index: Int) {
        expandedIndices.add(index)
    }
    
    fun collapse(index: Int) {
        expandedIndices.remove(index)
    }
    
    fun isExpanded(index: Int): Boolean {
        return expandedIndices.contains(index)
    }
    
    fun clear() {
        expandedIndices.clear()
    }
}
```

### AccordionAnimationManager

```kotlin
class AccordionAnimationManager {
    
    fun expand(index: Int) {
        // Animar expansión
    }
    
    fun collapse(index: Int) {
        // Animar colapso
    }
}
```

### AccordionNotifier

```kotlin
class AccordionNotifier {
    
    fun notifyExpanded(index: Int) {
        // Notificar expansión
    }
    
    fun notifyCollapsed(index: Int) {
        // Notificar colapso
    }
}
```

## Integración con UI

```kotlin
@Composable
fun AccordionScreen(
    viewModel: AccordionViewModel = koinViewModel()
) {
    val items by viewModel.items.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppAccordion.Render(items, config)
}
```

## Manejo de errores

```kotlin
sealed class AccordionException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : AccordionException(message)
    class AnimationFailed(message: String) : AccordionException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Animación:** < 300ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Animación eficiente** — animación optimizada
3. **Renderizado condicional** — solo renderizar si está expandido

## Seguridad

1. **Validación de índice** — índice válido
2. **Validación de ítems** — ítems no vacíos
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppAccordion`
2. Implementar `AccordionRenderer`
3. Implementar `AccordionState`
4. Implementar `AccordionAnimationManager`
5. Implementar `AccordionNotifier`
6. Tests unitarios
