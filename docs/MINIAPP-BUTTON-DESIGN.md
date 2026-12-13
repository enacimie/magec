# Design: MiniAppButton

## Overview

The MiniAppButton manages buttons for mini-apps. It provides buttons with different styles, states and actions.

## Responsibilities

1. **Render** buttons defined in YAML
2. **Manage** button states
3. **Handle** button actions
4. **Validate** visibility and enablement

## Architecture

```
MiniAppButton
├── ButtonRenderer (button renderer)
├── ButtonState (button state)
├── ButtonActionManager (manager actions)
└── ButtonValidator (button validator)
```

## button Flow

```
1. MiniAppButton.render(action)
   └── ButtonRenderer.render(action)
       └── Check visibility
       └── Check enablement
       └── Render button
       └── Return ButtonView
   
2. MiniAppButton.execute(action)
   └── ButtonActionManager.execute(action)
       └── Navigate
       └── Save
       └── Delete
       └── Custom
```

## Components

### MiniAppButton

```kotlin
class MiniAppButton(
    private val renderer: ButtonRenderer,
    private val state: ButtonState,
    private val actionManager: ButtonActionManager,
    private val validator: ButtonValidator
) {
    /**
     * Renders a button.
     */
    @Composable
    fun Render(action: Action) {
        renderer.Render(action)
    }
    
    /**
     * Runs a button action.
     */
    suspend fun execute(action: Action) {
        actionManager.execute(action)
    }
    
    /**
     * Checks if a button is visible.
     */
    fun isVisible(action: Action): Boolean {
        return validator.isVisible(action)
    }
    
    /**
     * Checks if a button is enabled.
     */
    fun isEnabled(action: Action): Boolean {
        return validator.isEnabled(action)
    }
}
```

### ButtonRenderer

```kotlin
class ButtonRenderer {
    
    @Composable
    fun Render(action: Action) {
        when (action.style) {
            ButtonStyle.PRIMARY -> PrimaryButton(action)
            ButtonStyle.SECONDARY -> SecondaryButton(action)
            ButtonStyle.OUTLINED -> OutlinedButton(action)
            ButtonStyle.TEXT -> TextButton(action)
            ButtonStyle.FAB -> FloatingActionButton(action)
        }
    }
    
    @Composable
    private fun PrimaryButton(action: Action) {
        Button(
            onClick = { /* Run action */ },
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun SecondaryButton(action: Action) {
        Button(
            onClick = { /* Run action */ },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary
            ),
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun OutlinedButton(action: Action) {
        OutlinedButton(
            onClick = { /* Run action */ },
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun TextButton(action: Action) {
        TextButton(
            onClick = { /* Run action */ },
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun FloatingActionButton(action: Action) {
        FloatingActionButton(
            onClick = { /* Run action */ }
        ) {
            Icon(
                imageVector = getIcon(action.icon),
                contentDescription = action.label
            )
        }
    }
    
    private fun getIcon(iconName: String?): ImageVector {
        return when (iconName) {
            "add" -> Icons.Default.Add
            "edit" -> Icons.Default.Edit
            "delete" -> Icons.Default.Delete
            "share" -> Icons.Default.Share
            else -> Icons.Default.Star
        }
    }
}

enum class ButtonStyle {
    PRIMARY,
    SECONDARY,
    OUTLINED,
    TEXT,
    FAB
}
```

### ButtonState

```kotlin
class ButtonState {
    private var isLoading = false
    private var isEnabled = true
    
    fun setLoading(loading: Boolean) {
        isLoading = loading
    }
    
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
    }
    
    fun isLoading(): Boolean {
        return isLoading
    }
    
    fun isEnabled(): Boolean {
        return isEnabled
    }
}
```

### ButtonActionManager

```kotlin
class ButtonActionManager(
    private val navController: NavController,
    private val pluginRegistry: PluginRegistry
) {
    suspend fun execute(action: Action) {
        when (action.type) {
            ActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            ActionType.BACK -> navController.popBackStack()
            ActionType.SAVE -> { /* Save */ }
            ActionType.DELETE -> { /* Delete */ }
            ActionType.SET -> { /* Set value */ }
            ActionType.CALL_PLUGIN -> {
                pluginRegistry.dispatchAction(
                    "${action.field}.${action.route}",
                    ActionInput()
                )
            }
            ActionType.OPEN_URL -> { /* Open URL */ }
            ActionType.SHARE -> { /* Sharing */ }
            ActionType.LOGOUT -> { /* log out */ }
            ActionType.SHOW_SNACKBAR -> { /* Show snackbar */ }
            ActionType.SHOW_DIALOG -> { /* Show dialog */ }
            ActionType.REFRESH -> { /* Update */ }
            ActionType.SUBMIT_FORM -> { /* Send form */ }
        }
    }
}
```

### ButtonValidator

```kotlin
class ButtonValidator {
    
    fun isVisible(action: Action): Boolean {
        // Check visibility per visibleIf
        return true
    }
    
    fun isEnabled(action: Action): Boolean {
        // Check enablement per enabledIf
        return action.enabled
    }
}
```

## UI integration

```kotlin
@Composable
fun ButtonScreen(
    viewModel: ButtonViewModel = koinViewModel()
) {
    val actions by viewModel.actions.collectAsState()
    
    Column {
        actions.forEach { action ->
            MiniAppButton.Render(action)
        }
    }
}
```

## Error handling

```kotlin
sealed class ButtonException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ButtonException(message)
    class ActionFailed(message: String) : ButtonException(message)
    class InvalidState(message: String) : ButtonException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Action:** < 10ms
- **Validation:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **conditional rendering** - only render if it is visible
3. **efficient validation** - validation optimized

## Security

1. **Validation action** - action valid
2. **visibility validation** - visibleIf valid
3. **enablement validation** - enabledIf valid

## Next steps

1. Implement `MiniAppButton`
2. Implement `ButtonRenderer`
3. Implement `ButtonState`
4. Implement `ButtonActionManager`
5. Implement `ButtonValidator`
6. Tests unitarios
