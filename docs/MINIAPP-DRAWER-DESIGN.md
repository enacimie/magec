# Design: MiniAppDrawer

## Overview

The MiniAppDrawer manages the drawers for mini-apps. It provides panels side with navigation and content custom.

## Responsibilities

1. **Render** drawers defined in YAML
2. **Manage** apertura and drawer close
3. **Show** drawer content
4. **Notify** drawer changes

## Architecture

```
MiniAppDrawer
├── DrawerRenderer (drawer renderer)
├── DrawerState (drawer state)
├── DrawerAnimationManager (animation manager)
└── DrawerNotifier (drawer notifier)
```

## drawer Flow

```
1. MiniAppDrawer.render(content, config)
   └── DrawerRenderer.render(content, config)
       └── Show drawer
       └── Configure animation
       └── Return DrawerView
   
2. MiniAppDrawer.open()
   └── DrawerState.open()
       └── Open drawer
       └── Notify change
   
3. MiniAppDrawer.close()
   └── DrawerState.close()
       └── Close drawer
       └── Notify change
```

## Components

### MiniAppDrawer

```kotlin
class MiniAppDrawer(
    private val renderer: DrawerRenderer,
    private val state: DrawerState,
    private val animationManager: DrawerAnimationManager,
    private val notifier: DrawerNotifier
) {
    /**
     * Renders a drawer.
     */
    @Composable
    fun Render(content: @Composable () -> Unit, config: DrawerConfig? = null) {
        renderer.Render(content, config)
    }
    
    /**
     * Opens the drawer.
     */
    fun open() {
        state.open()
        animationManager.open()
        notifier.notifyOpened()
    }
    
    /**
     * Closes the drawer.
     */
    fun close() {
        state.close()
        animationManager.close()
        notifier.notifyClosed()
    }
    
    /**
     * Alterna the drawer.
     */
    fun toggle() {
        if (state.isOpen()) {
            close()
        } else {
            open()
        }
    }
    
    /**
     * Checks if the drawer is abierto.
     */
    fun isOpen(): Boolean {
        return state.isOpen()
    }
}

data class DrawerConfig(
    val width: Dp = 300.dp,
    val elevation: Dp = 16.dp,
    val animationDuration: Int = 300
)
```

### DrawerRenderer

```kotlin
class DrawerRenderer {
    
    @Composable
    fun Render(content: @Composable () -> Unit, config: DrawerConfig?) {
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(config?.width ?: 300.dp)
                ) {
                    content()
                }
            }
        ) {
            // Content main
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                // The content main to renders here
            }
        }
    }
}
```

### DrawerState

```kotlin
class DrawerState {
    private var isOpen = false
    
    fun open() {
        isOpen = true
    }
    
    fun close() {
        isOpen = false
    }
    
    fun isOpen(): Boolean {
        return isOpen
    }
}
```

### DrawerAnimationManager

```kotlin
class DrawerAnimationManager {
    
    fun open() {
        // Animate apertura
    }
    
    fun close() {
        // Animate close
    }
}
```

### DrawerNotifier

```kotlin
class DrawerNotifier {
    
    fun notifyOpened() {
        // Notify apertura
    }
    
    fun notifyClosed() {
        // Notify close
    }
}
```

## UI integration

```kotlin
@Composable
fun DrawerScreen(
    viewModel: DrawerViewModel = koinViewModel()
) {
    val isOpen by viewModel.isOpen.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppDrawer.Render(
        content = {
            // drawer Content
        },
        config = config
    )
}
```

## Error handling

```kotlin
sealed class DrawerException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : DrawerException(message)
    class AnimationFailed(message: String) : DrawerException(message)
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
3. **conditional rendering** - only render if is abierto

## Security

1. **Validation of configuration** - configuration valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppDrawer`
2. Implement `DrawerRenderer`
3. Implement `DrawerState`
4. Implement `DrawerAnimationManager`
5. Implement `DrawerNotifier`
6. Tests unitarios
