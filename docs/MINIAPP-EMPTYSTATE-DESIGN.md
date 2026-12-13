# Design: MiniAppEmptyState

## Overview

The MiniAppEmptyState component manages mini-app empty states. It provides empty-state screens with icons, messages and actions.

## Responsibilities

1. **Render** empty states defined in YAML
2. **Show** icons and messages
3. **Manage** empty action state
4. **Customize** per context

## Architecture

```
MiniAppEmptyState
├── EmptyStateRenderer (state renderer)
├── EmptyState (empty state)
├── EmptyStateActionManager (manager actions)
└── EmptyIconProvider (icons proveedor)
```

## empty Flow state

```
1. MiniAppEmptyState.render(screen)
   └── EmptyStateRenderer.render(screen)
       └── Get empty configuration state
       └── Show icon
       └── Show message
       └── Show action
       └── Return EmptyStateView
   
2. MiniAppEmptyState.executeAction(action)
   └── EmptyStateActionManager.execute(action)
       └── Navigate
       └── Recargar
       └── Create new
```

## Components

### MiniAppEmptyState

```kotlin
class MiniAppEmptyState(
    private val renderer: EmptyStateRenderer,
    private val state: EmptyState,
    private val actionManager: EmptyStateActionManager,
    private val iconProvider: EmptyIconProvider
) {
    /**
     * Renders an empty state.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Runs an empty action state.
     */
    fun executeAction(action: Action) {
        actionManager.execute(action)
    }
    
    /**
     * Returns the empty icon state.
     */
    fun getIcon(screen: Screen): ImageVector {
        return iconProvider.getIcon(screen.empty?.icon)
    }
    
    /**
     * Returns the empty message state.
     */
    fun getMessage(screen: Screen): String {
        return screen.empty?.title ?: "No items found"
    }
}

data class EmptyConfig(
    val icon: String?,
    val title: String,
    val message: String?,
    val actionLabel: String?
)
```

### EmptyStateRenderer

```kotlin
class EmptyStateRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = getIcon(screen),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = screen.empty?.title ?: "No items found",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Message
            screen.empty?.message?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // Action
            screen.empty?.actionLabel?.let { actionLabel ->
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* Run action */ }
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
    
    private fun getIcon(screen: Screen): ImageVector {
        return when (screen.empty?.icon) {
            "inbox" -> Icons.Default.Inbox
            "search" -> Icons.Default.Search
            "error" -> Icons.Default.Error
            else -> Icons.Default.Info
        }
    }
}
```

### EmptyState

```kotlin
class EmptyState {
    private var isEmpty = false
    private var icon: String? = null
    private var title: String? = null
    private var message: String? = null
    private var actionLabel: String? = null
    
    fun setEmpty(isEmpty: Boolean, config: EmptyConfig? = null) {
        this.isEmpty = isEmpty
        this.icon = config?.icon
        this.title = config?.title
        this.message = config?.message
        this.actionLabel = config?.actionLabel
    }
    
    fun isEmpty(): Boolean {
        return isEmpty
    }
    
    fun getIcon(): String? {
        return icon
    }
    
    fun getTitle(): String? {
        return title
    }
    
    fun getMessage(): String? {
        return message
    }
    
    fun getActionLabel(): String? {
        return actionLabel
    }
    
    fun clear() {
        isEmpty = false
        icon = null
        title = null
        message = null
        actionLabel = null
    }
}
```

### EmptyStateActionManager

```kotlin
class EmptyStateActionManager(
    private val navController: NavController
) {
    fun execute(action: Action) {
        when (action.type) {
            ActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            ActionType.REFRESH -> { /* Recargar */ }
            ActionType.CREATE -> { /* Create new */ }
            else -> { /* No-op */ }
        }
    }
}
```

### EmptyIconProvider

```kotlin
class EmptyIconProvider {
    
    fun getIcon(iconName: String?): ImageVector {
        return when (iconName) {
            "inbox" -> Icons.Default.Inbox
            "search" -> Icons.Default.Search
            "error" -> Icons.Default.Error
            "warning" -> Icons.Default.Warning
            "info" -> Icons.Default.Info
            else -> Icons.Default.Info
        }
    }
}
```

## UI integration

```kotlin
@Composable
fun EmptyStateScreen(
    viewModel: EmptyStateViewModel = koinViewModel()
) {
    val isEmpty by viewModel.isEmpty.collectAsState()
    val emptyConfig by viewModel.emptyConfig.collectAsState()
    
    if (isEmpty) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = EmptyIconProvider().getIcon(emptyConfig?.icon),
                contentDescription = null,
                modifier = Modifier.size(64.dp)
            )
            
            Text(
                text = emptyConfig?.title ?: "No items found",
                style = MaterialTheme.typography.titleMedium
            )
            
            emptyConfig?.message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            emptyConfig?.actionLabel?.let {
                Button(onClick = { viewModel.executeAction() }) {
                    Text(it)
                }
            }
        }
    }
}
```

## Error handling

```kotlin
sealed class EmptyStateException(message: String) : Exception(message) {
    class InvalidIcon(message: String) : EmptyStateException(message)
    class InvalidAction(message: String) : EmptyStateException(message)
    class RenderFailed(message: String) : EmptyStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Action execution:** < 10ms

### Optimizations

1. **state cache** - state in memory
2. **conditional rendering** - only render if is empty
3. **Icons predefinidos** - icons in memory

## Security

1. **icon validation** - icon valid
2. **Validation action** - action valid
3. **HTML escape** - avoid XSS in messages

## Next steps

1. Implement `MiniAppEmptyState`
2. Implement `EmptyStateRenderer`
3. Implement `EmptyState`
4. Implement `EmptyStateActionManager`
5. Implement `EmptyIconProvider`
6. Tests unitarios
