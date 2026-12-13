# Design: MiniAppAccordion

## Overview

The MiniAppAccordion manages the accordions for mini-apps. It provides sections expandibles with animations smooth.

## Responsibilities

1. **Render** accordions defined in YAML
2. **Manage** sections expansion
3. **Show** expansion icons
4. **Notify** expansion changes

## Architecture

```
MiniAppAccordion
├── AccordionRenderer (accordion renderer)
├── AccordionState (state accordion)
├── AccordionAnimationManager (animation manager)
└── AccordionNotifier (accordion notifier)
```

## Flow accordion

```
1. MiniAppAccordion.render(items, config)
   └── AccordionRenderer.render(items, config)
       └── Show accordion
       └── Configure animation
       └── Return AccordionView
   
2. MiniAppAccordion.expand(index)
   └── AccordionState.expand(index)
       └── Expandir section
       └── Notify change
   
3. MiniAppAccordion.collapse(index)
   └── AccordionState.collapse(index)
       └── Colapsar section
       └── Notify change
```

## Components

### MiniAppAccordion

```kotlin
class MiniAppAccordion(
    private val renderer: AccordionRenderer,
    private val state: AccordionState,
    private val animationManager: AccordionAnimationManager,
    private val notifier: AccordionNotifier
) {
    /**
     * Renders an accordion.
     */
    @Composable
    fun Render(items: List<AccordionItem>, config: AccordionConfig? = null) {
        renderer.Render(items, config)
    }
    
    /**
     * Expande to section.
     */
    fun expand(index: Int) {
        state.expand(index)
        animationManager.expand(index)
        notifier.notifyExpanded(index)
    }
    
    /**
     * Colapsa to section.
     */
    fun collapse(index: Int) {
        state.collapse(index)
        animationManager.collapse(index)
        notifier.notifyCollapsed(index)
    }
    
    /**
     * Alterna to section.
     */
    fun toggle(index: Int) {
        if (state.isExpanded(index)) {
            collapse(index)
        } else {
            expand(index)
        }
    }
    
    /**
     * Checks if to section is expandida.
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
                // Icon
                item.icon?.let { iconName ->
                    Icon(
                        imageVector = getIcon(iconName),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                
                // Title
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                
                // expansion Icon
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand"
                )
            }
            
            // Content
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
        // Animate expansion
    }
    
    fun collapse(index: Int) {
        // Animate colapso
    }
}
```

### AccordionNotifier

```kotlin
class AccordionNotifier {
    
    fun notifyExpanded(index: Int) {
        // Notify expansion
    }
    
    fun notifyCollapsed(index: Int) {
        // Notify colapso
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class AccordionException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : AccordionException(message)
    class AnimationFailed(message: String) : AccordionException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Animation:** < 300ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient animation** - animation optimized
3. **conditional rendering** - only render if is expandido

## Security

1. **index validation** - index valid
2. **items validation** - items non-empty
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppAccordion`
2. Implement `AccordionRenderer`
3. Implement `AccordionState`
4. Implement `AccordionAnimationManager`
5. Implement `AccordionNotifier`
6. Tests unitarios
