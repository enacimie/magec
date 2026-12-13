# Design: MiniAppTabs

## Overview

The MiniAppTabs manages the tabs for mini-apps. It provides tabs with icons, indicators and gestures.

## Responsibilities

1. **Render** tabs defined in YAML
2. **Manage** tabs selection
3. **Show** tab indicators
4. **Notify** tab changes

## Architecture

```
MiniAppTabs
├── TabsRenderer (tab renderer)
├── TabsState (tab state)
├── TabIndicatorManager (indicator manager)
└── TabsNotifier (tab notifier)
```

## tabs Flow

```
1. MiniAppTabs.render(tabs, config)
   └── TabsRenderer.render(tabs, config)
       └── Show tabs
       └── Configure indicators
       └── Return TabsView
   
2. MiniAppTabs.select(index)
   └── TabsState.select(index)
       └── Set selection
       └── Notify change
```

## Components

### MiniAppTabs

```kotlin
class MiniAppTabs(
    private val renderer: TabsRenderer,
    private val state: TabsState,
    private val indicatorManager: TabIndicatorManager,
    private val notifier: TabsNotifier
) {
    /**
     * Renders a tabs grupo.
     */
    @Composable
    fun Render(tabs: List<TabItem>, config: TabsConfig? = null) {
        renderer.Render(tabs, config)
    }
    
    /**
     * Selects a tab.
     */
    fun select(index: Int) {
        state.select(index)
        indicatorManager.update(index)
        notifier.notifyChanged(index)
    }
    
    /**
     * Returns the tab selected.
     */
    fun getSelectedIndex(): Int {
        return state.getSelectedIndex()
    }
    
    /**
     * Checks if a tab is selected.
     */
    fun isSelected(index: Int): Boolean {
        return state.isSelected(index)
    }
}

data class TabItem(
    val title: String,
    val icon: String? = null,
    val badge: Int? = null
)

data class TabsConfig(
    val scrollable: Boolean = false,
    val showIndicator: Boolean = true,
    val indicatorColor: Color? = null
)
```

### TabsRenderer

```kotlin
class TabsRenderer {
    
    @Composable
    fun Render(tabs: List<TabItem>, config: TabsConfig?) {
        val selectedIndex = remember { mutableStateOf(0) }
        
        Column {
            // Tab Row
            if (config?.scrollable == true) {
                ScrollableTabRow(
                    selectedTabIndex = selectedIndex.value,
                    edgePadding = 0.dp
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = selectedIndex.value == index,
                            onClick = { selectedIndex.value = index },
                            text = { Text(tab.title) },
                            icon = tab.icon?.let { iconName ->
                                {
                                    Icon(
                                        imageVector = getIcon(iconName),
                                        contentDescription = null
                                    )
                                }
                            }
                        )
                    }
                }
            } else {
                TabRow(
                    selectedTabIndex = selectedIndex.value
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = selectedIndex.value == index,
                            onClick = { selectedIndex.value = index },
                            text = { Text(tab.title) },
                            icon = tab.icon?.let { iconName ->
                                {
                                    Icon(
                                        imageVector = getIcon(iconName),
                                        contentDescription = null
                                    )
                                }
                            }
                        )
                    }
                }
            }
            
            // the tab Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Text(
                    text = "Tab ${selectedIndex.value + 1} content",
                    modifier = Modifier.align(Alignment.Center)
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

### TabsState

```kotlin
class TabsState {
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

### TabIndicatorManager

```kotlin
class TabIndicatorManager {
    
    fun update(index: Int) {
        // Update tab indicator
    }
}
```

### TabsNotifier

```kotlin
class TabsNotifier {
    
    fun notifyChanged(index: Int) {
        // Notify tab change
    }
}
```

## UI integration

```kotlin
@Composable
fun TabsScreen(
    viewModel: TabsViewModel = koinViewModel()
) {
    val tabs by viewModel.tabs.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppTabs.Render(tabs, config)
}
```

## Error handling

```kotlin
sealed class TabsException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : TabsException(message)
    class EmptyTabs(message: String) : TabsException(message)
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
2. **tabs validation** - tabs not empty
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppTabs`
2. Implement `TabsRenderer`
3. Implement `TabsState`
4. Implement `TabIndicatorManager`
5. Implement `TabsNotifier`
6. Tests unitarios
