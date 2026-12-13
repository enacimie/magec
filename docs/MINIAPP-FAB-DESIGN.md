# Design: MiniAppFab

## Overview

The MiniAppFab manages the FABs for mini-apps. It provides buttons action flotantes with different styles and posiciones.

## Responsibilities

1. **Render** FABs defined in YAML
2. **Manage** FAB visibility
3. **Show** FABs with different styles
4. **Notify** FAB changes

## Architecture

```
MiniAppFab
├── FabRenderer (FAB renderer)
├── FabState (FAB state)
├── FabActionManager (manager actions)
└── FabNotifier (FAB notifier)
```

## FAB Flow

```
1. MiniAppFab.render(config)
   └── FabRenderer.render(config)
       └── Show FAB
       └── Apply style
       └── Return FabView
   
2. MiniAppFab.execute(action)
   └── FabActionManager.execute(action)
       └── Navigate
       └── Create
       └── Custom
```

## Components

### MiniAppFab

```kotlin
class MiniAppFab(
    private val renderer: FabRenderer,
    private val state: FabState,
    private val actionManager: FabActionManager,
    private val notifier: FabNotifier
) {
    /**
     * Renders a FAB.
     */
    @Composable
    fun Render(config: FabConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Runs the FAB action.
     */
    fun execute(action: FabAction) {
        actionManager.execute(action)
    }
    
    /**
     * Reveals the FAB.
     */
    fun show() {
        state.show()
        notifier.notifyShown()
    }
    
    /**
     * Oculta the FAB.
     */
    fun hide() {
        state.hide()
        notifier.notifyHidden()
    }
    
    /**
     * Checks if the FAB is visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}

data class FabConfig(
    val icon: String = "add",
    val label: String? = null,
    val position: FabPosition = FabPosition.END,
    val size: FabSize = FabSize.NORMAL
)

enum class FabPosition {
    START,
    END,
    CENTER
}

enum class FabSize {
    SMALL,
    NORMAL,
    LARGE
}

data class FabAction(
    val type: FabActionType,
    val route: String? = null
)

enum class FabActionType {
    NAVIGATE,
    CREATE,
    CUSTOM
}
```

### FabRenderer

```kotlin
class FabRenderer {
    
    @Composable
    fun Render(config: FabConfig?) {
        val icon = config?.icon ?: "add"
        val label = config?.label
        val position = config?.position ?: FabPosition.END
        val size = config?.size ?: FabSize.NORMAL
        
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = when (position) {
                FabPosition.START -> Alignment.BottomStart
                FabPosition.END -> Alignment.BottomEnd
                FabPosition.CENTER -> Alignment.BottomCenter
            }
        ) {
            when (size) {
                FabSize.SMALL -> SmallFloatingActionButton(
                    onClick = { /* Run action */ }
                ) {
                    Icon(
                        imageVector = getIcon(icon),
                        contentDescription = label
                    )
                }
                FabSize.NORMAL -> FloatingActionButton(
                    onClick = { /* Run action */ }
                ) {
                    Icon(
                        imageVector = getIcon(icon),
                        contentDescription = label
                    )
                }
                FabSize.LARGE -> LargeFloatingActionButton(
                    onClick = { /* Run action */ }
                ) {
                    Icon(
                        imageVector = getIcon(icon),
                        contentDescription = label,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "add" -> Icons.Default.Add
            "edit" -> Icons.Default.Edit
            "delete" -> Icons.Default.Delete
            "share" -> Icons.Default.Share
            "search" -> Icons.Default.Search
            "settings" -> Icons.Default.Settings
            else -> Icons.Default.Add
        }
    }
}
```

### FabState

```kotlin
class FabState {
    private var isVisible = false
    
    fun show() {
        isVisible = true
    }
    
    fun hide() {
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
}
```

### FabActionManager

```kotlin
class FabActionManager(
    private val navController: NavController
) {
    fun execute(action: FabAction) {
        when (action.type) {
            FabActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            FabActionType.CREATE -> { /* Create */ }
            FabActionType.CUSTOM -> { /* Custom */ }
        }
    }
}
```

### FabNotifier

```kotlin
class FabNotifier {
    
    fun notifyShown() {
        // Notify that the FAB appeared
    }
    
    fun notifyHidden() {
        // Notify that the FAB disappeared
    }
}
```

## UI integration

```kotlin
@Composable
fun FabScreen(
    viewModel: FabViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible) {
        MiniAppFab.Render(config)
    }
}
```

## Error handling

```kotlin
sealed class FabException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : FabException(message)
    class ActionFailed(message: String) : FabException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Action:** < 10ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **conditional rendering** - only render if is visible
3. **efficient notification** - notification optimized

## Security

1. **Validation of configuration** - configuration valid
2. **Validation action** - action valid
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppFab`
2. Implement `FabRenderer`
3. Implement `FabState`
4. Implement `FabActionManager`
5. Implement `FabNotifier`
6. Tests unitarios
