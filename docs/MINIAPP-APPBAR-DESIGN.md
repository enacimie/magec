# Design: MiniAppAppBar

## Overview

The MiniAppAppBar manages the app bars for mini-apps. It provides upper bars with title, actions and navigation.

## Responsibilities

1. **Render** app bars defined in YAML
2. **Manage** bar actions
3. **Show** title and subtitle
4. **Notify** bar changes

## Architecture

```
MiniAppAppBar
├── AppBarRenderer (bar renderer)
├── AppBarState (bar state)
├── AppBarActionManager (manager actions)
└── AppBarNotifier (bar notifier)
```

## bar Flow

```
1. MiniAppAppBar.render(config)
   └── AppBarRenderer.render(config)
       └── Show bar
       └── Configure actions
       └── Return AppBarView
   
2. MiniAppAppBar.executeAction(action)
   └── AppBarActionManager.execute(action)
       └── Navigate
       └── Search
       └── Custom
```

## Components

### MiniAppAppBar

```kotlin
class MiniAppAppBar(
    private val renderer: AppBarRenderer,
    private val state: AppBarState,
    private val actionManager: AppBarActionManager,
    private val notifier: AppBarNotifier
) {
    /**
     * Renders an app bar.
     */
    @Composable
    fun Render(config: AppBarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Runs to bar action.
     */
    fun executeAction(action: AppBarAction) {
        actionManager.execute(action)
    }
    
    /**
     * Sets the bar title.
     */
    fun setTitle(title: String) {
        state.setTitle(title)
        notifier.notifyTitleChanged(title)
    }
    
    /**
     * Returns the bar title.
     */
    fun getTitle(): String {
        return state.getTitle()
    }
    
    /**
     * Sets the bar subtitle.
     */
    fun setSubtitle(subtitle: String) {
        state.setSubtitle(subtitle)
        notifier.notifySubtitleChanged(subtitle)
    }
    
    /**
     * Returns the bar subtitle.
     */
    fun getSubtitle(): String {
        return state.getSubtitle()
    }
}

data class AppBarConfig(
    val title: String,
    val subtitle: String? = null,
    val showBackButton: Boolean = true,
    val actions: List<AppBarAction> = emptyList()
)

data class AppBarAction(
    val icon: String,
    val label: String,
    val type: AppBarActionType,
    val route: String? = null
)

enum class AppBarActionType {
    NAVIGATE,
    SEARCH,
    SETTINGS,
    CUSTOM
}
```

### AppBarRenderer

```kotlin
class AppBarRenderer {
    
    @Composable
    fun Render(config: AppBarConfig?) {
        val title = config?.title ?: ""
        val subtitle = config?.subtitle
        val showBackButton = config?.showBackButton ?: true
        val actions = config?.actions ?: emptyList()
        
        Column {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge
                        )
                        subtitle?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                navigationIcon = if (showBackButton) {
                    {
                        IconButton(
                            onClick = { /* Navigate back */ }
                        ) {
                            Icon(Icons.Default.ArrowBack, "Back")
                        }
                    }
                } else null,
                actions = {
                    actions.forEach { action ->
                        IconButton(
                            onClick = { /* Run action */ }
                        ) {
                            Icon(
                                imageVector = getIcon(action.icon),
                                contentDescription = action.label
                            )
                        }
                    }
                }
            )
        }
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "search" -> Icons.Default.Search
            "settings" -> Icons.Default.Settings
            "more" -> Icons.Default.MoreVert
            "share" -> Icons.Default.Share
            "favorite" -> Icons.Default.Favorite
            else -> Icons.Default.Star
        }
    }
}
```

### AppBarState

```kotlin
class AppBarState {
    private var title = ""
    private var subtitle: String? = null
    
    fun setTitle(title: String) {
        this.title = title
    }
    
    fun getTitle(): String {
        return title
    }
    
    fun setSubtitle(subtitle: String) {
        this.subtitle = subtitle
    }
    
    fun getSubtitle(): String? {
        return subtitle
    }
}
```

### AppBarActionManager

```kotlin
class AppBarActionManager(
    private val navController: NavController
) {
    fun execute(action: AppBarAction) {
        when (action.type) {
            AppBarActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            AppBarActionType.SEARCH -> { /* Search */ }
            AppBarActionType.SETTINGS -> { /* Configuration */ }
            AppBarActionType.CUSTOM -> { /* Custom */ }
        }
    }
}
```

### AppBarNotifier

```kotlin
class AppBarNotifier {
    
    fun notifyTitleChanged(title: String) {
        // Notify title change
    }
    
    fun notifySubtitleChanged(subtitle: String) {
        // Notify subtitle change
    }
}
```

## UI integration

```kotlin
@Composable
fun AppBarScreen(
    viewModel: AppBarViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppAppBar.Render(config)
}
```

## Error handling

```kotlin
sealed class AppBarException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : AppBarException(message)
    class ActionFailed(message: String) : AppBarException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Action:** < 10ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **Validation of configuration** - configuration valid
2. **Validation action** - action valid
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppAppBar`
2. Implement `AppBarRenderer`
3. Implement `AppBarState`
4. Implement `AppBarActionManager`
5. Implement `AppBarNotifier`
6. Tests unitarios
