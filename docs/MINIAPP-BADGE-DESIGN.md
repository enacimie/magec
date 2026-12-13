# Design: MiniAppBadge

## Overview

The MiniAppBadge component manages mini-app badges. It provides numeric or dot indicators on top of icons.

## Responsibilities

1. **Render** badges defined in YAML
2. **Manage** values badge
3. **Show** badges sobre icons
4. **Notify** changes badge

## Architecture

```
MiniAppBadge
├── BadgeRenderer (badge renderer)
├── BadgeState (state badge)
├── BadgeCounter (badges contador)
└── BadgeNotifier (badge notifier)
```

## Flow badge

```
1. MiniAppBadge.render(count, config)
   └── BadgeRenderer.render(count, config)
       └── Show badge
       └── Apply style
       └── Return BadgeView
   
2. MiniAppBadge.setCount(count)
   └── BadgeState.setCount(count)
       └── Set contador
       └── Notify change
   
3. MiniAppBadge.increment()
   └── BadgeCounter.increment()
       └── Incrementar contador
       └── Notify change
```

## Components

### MiniAppBadge

```kotlin
class MiniAppBadge(
    private val renderer: BadgeRenderer,
    private val state: BadgeState,
    private val counter: BadgeCounter,
    private val notifier: BadgeNotifier
) {
    /**
     * Renders a badge.
     */
    @Composable
    fun Render(count: Int, config: BadgeConfig? = null) {
        renderer.Render(count, config)
    }
    
    /**
     * Sets the badge contador.
     */
    fun setCount(count: Int) {
        state.setCount(count)
        notifier.notifyChanged(count)
    }
    
    /**
     * Incrementa the badge contador.
     */
    fun increment() {
        counter.increment()
        notifier.notifyChanged(counter.getCount())
    }
    
    /**
     * Decrementa the badge contador.
     */
    fun decrement() {
        counter.decrement()
        notifier.notifyChanged(counter.getCount())
    }
    
    /**
     * Returns the contador current.
     */
    fun getCount(): Int {
        return state.getCount()
    }
    
    /**
     * Clears the contador.
     */
    fun clear() {
        state.clear()
        notifier.notifyChanged(0)
    }
}

data class BadgeConfig(
    val maxCount: Int = 99,
    val showZero: Boolean = false,
    val position: BadgePosition = BadgePosition.TOP_END
)

enum class BadgePosition {
    TOP_START,
    TOP_END,
    BOTTOM_START,
    BOTTOM_END
}
```

### BadgeRenderer

```kotlin
class BadgeRenderer {
    
    @Composable
    fun Render(count: Int, config: BadgeConfig?) {
        val showBadge = count > 0 || (config?.showZero == true && count == 0)
        
        if (showBadge) {
            Box {
                // Badge
                Surface(
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.TopEnd),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = formatCount(count, config?.maxCount ?: 99),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
    
    private fun formatCount(count: Int, maxCount: Int): String {
        return if (count > maxCount) "$maxCount+" else count.toString()
    }
}
```

### BadgeState

```kotlin
class BadgeState {
    private var count = 0
    
    fun setCount(count: Int) {
        this.count = count
    }
    
    fun getCount(): Int {
        return count
    }
    
    fun clear() {
        count = 0
    }
}
```

### BadgeCounter

```kotlin
class BadgeCounter(
    private val state: BadgeState
) {
    fun increment() {
        state.setCount(state.getCount() + 1)
    }
    
    fun decrement() {
        state.setCount(maxOf(0, state.getCount() - 1))
    }
    
    fun getCount(): Int {
        return state.getCount()
    }
}
```

### BadgeNotifier

```kotlin
class BadgeNotifier {
    
    fun notifyChanged(count: Int) {
        // Notify contador change
    }
}
```

## UI integration

```kotlin
@Composable
fun BadgeScreen(
    viewModel: BadgeViewModel = koinViewModel()
) {
    val count by viewModel.count.collectAsState()
    
    Box {
        Icon(
            imageVector = Icons.Default.Notifications,
            contentDescription = "Notifications"
        )
        
        MiniAppBadge.Render(count)
    }
}
```

## Error handling

```kotlin
sealed class BadgeException(message: String) : Exception(message) {
    class InvalidCount(message: String) : BadgeException(message)
    class Overflow(message: String) : BadgeException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Update:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **contador validation** - contador valid
2. **contador limit** - contador >= 0
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppBadge`
2. Implement `BadgeRenderer`
3. Implement `BadgeState`
4. Implement `BadgeCounter`
5. Implement `BadgeNotifier`
6. Tests unitarios
