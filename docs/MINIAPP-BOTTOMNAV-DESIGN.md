# Design: MiniAppBottomNavigation

## Overview

The MiniAppBottomNavigation manages navigation bottom for mini-apps. It provides navigation with icons, labels and badges.

## Responsibilities

1. **Render** navigation bottom defined in YAML
2. **Manage** navigation selection
3. **Show** badges in navigation
4. **Notify** navigation changes

## Architecture

```
MiniAppBottomNavigation
├── BottomNavRenderer (navigation renderer)
├── BottomNavState (navigation state)
├── BottomNavBadgeManager (badge manager)
└── BottomNavNotifier (navigation notifier)
```

## Navigation flow

```
1. MiniAppBottomNavigation.render(items, config)
   └── BottomNavRenderer.render(items, config)
       └── Show navigation
       └── Configure badges
       └── Return BottomNavView
   
2. MiniAppBottomNavigation.select(index)
   └── BottomNavState.select(index)
       └── Set selection
       └── Notify change
```

## Components

### MiniAppBottomNavigation

```kotlin
class MiniAppBottomNavigation(
    private val renderer: BottomNavRenderer,
    private val state: BottomNavState,
    private val badgeManager: BottomNavBadgeManager,
    private val notifier: BottomNavNotifier
) {
    /**
     * Renders a navigation bottom.
     */
    @Composable
    fun Render(items: List<BottomNavItem>, config: BottomNavConfig? = null) {
        renderer.Render(items, config)
    }
    
    /**
     * Selects a navigation item.
     */
    fun select(index: Int) {
        state.select(index)
        notifier.notifyChanged(index)
    }
    
    /**
     * Returns the item selected.
     */
    fun getSelectedIndex(): Int {
        return state.getSelectedIndex()
    }
    
    /**
     * Checks if an item is selected.
     */
    fun isSelected(index: Int): Boolean {
        return state.isSelected(index)
    }
    
    /**
     * Sets an item badge.
     */
    fun setBadge(index: Int, count: Int) {
        badgeManager.setBadge(index, count)
        notifier.notifyBadgeChanged(index, count)
    }
    
    /**
     * Clears an item badge.
     */
    fun clearBadge(index: Int) {
        badgeManager.clearBadge(index)
        notifier.notifyBadgeChanged(index, 0)
    }
}

data class BottomNavItem(
    val title: String,
    val icon: String,
    val route: String,
    val badge: Int? = null
)

data class BottomNavConfig(
    val showLabels: Boolean = true,
    val showBadges: Boolean = true
)
```

### BottomNavRenderer

```kotlin
class BottomNavRenderer {
    
    @Composable
    fun Render(items: List<BottomNavItem>, config: BottomNavConfig?) {
        val selectedIndex = remember { mutableStateOf(0) }
        
        NavigationBar {
            items.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = selectedIndex.value == index,
                    onClick = { selectedIndex.value = index },
                    icon = {
                        Box {
                            Icon(
                                imageVector = getIcon(item.icon),
                                contentDescription = item.title
                            )
                            
                            // Badge
                            if (config?.showBadges == true && item.badge != null && item.badge > 0) {
                                Badge(
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = if (item.badge > 99) "99+" else item.badge.toString()
                                    )
                                }
                            }
                        }
                    },
                    label = if (config?.showLabels == true) {
                        { Text(item.title) }
                    } else null
                )
            }
        }
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "home" -> Icons.Default.Home
            "search" -> Icons.Default.Search
            "settings" -> Icons.Default.Settings
            "person" -> Icons.Default.Person
            else -> Icons.Default.Star
        }
    }
}
```

### BottomNavState

```kotlin
class BottomNavState {
    private var selectedIndex = 0
    
    fun select(index: Int) {
        selectedIndex = index
    }
    
    fun getSelectedIndex(): Int {
        return selectedIndex
    }
    
    fun isSelected(index: Int): Boolean {
        return selectedIndex == index
    }
}
```

### BottomNavBadgeManager

```kotlin
class BottomNavBadgeManager {
    private val badges = mutableMapOf<Int, Int>()
    
    fun setBadge(index: Int, count: Int) {
        badges[index] = count
    }
    
    fun getBadge(index: Int): Int {
        return badges[index] ?: 0
    }
    
    fun clearBadge(index: Int) {
        badges.remove(index)
    }
}
```

### BottomNavNotifier

```kotlin
class BottomNavNotifier {
    
    fun notifyChanged(index: Int) {
        // Notify navigation change
    }
    
    fun notifyBadgeChanged(index: Int, count: Int) {
        // Notify change badge
    }
}
```

## UI integration

```kotlin
@Composable
fun BottomNavScreen(
    viewModel: BottomNavViewModel = koinViewModel()
) {
    val items by viewModel.items.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppBottomNavigation.Render(items, config)
}
```

## Error handling

```kotlin
sealed class BottomNavException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : BottomNavException(message)
    class EmptyItems(message: String) : BottomNavException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Selection:** < 16ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **index validation** - index valid
2. **items validation** - items non-empty
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppBottomNavigation`
2. Implement `BottomNavRenderer`
3. Implement `BottomNavState`
4. Implement `BottomNavBadgeManager`
5. Implement `BottomNavNotifier`
6. Tests unitarios
