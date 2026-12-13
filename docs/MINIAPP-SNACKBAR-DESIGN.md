# Design: MiniAppSnackbar

## Overview

The MiniAppSnackbar manages the snackbars for mini-apps. It provides notifications temporary with actions optional.

## Responsibilities

1. **Show** snackbars defined in YAML
2. **Manage** duration snackbars
3. **Handle** snackbar actions
4. **Notify** snackbar changes

## Architecture

```
MiniAppSnackbar
├── SnackbarRenderer (renderer snackbars)
├── SnackbarState (snackbar state)
├── SnackbarActionManager (manager actions)
└── SnackbarQueue (cola snackbars)
```

## snackbar Flow

```
1. MiniAppSnackbar.show(snackbar)
   └── SnackbarRenderer.show(snackbar)
       └── Add to the cola
       └── Show snackbar
       └── Start timeout
       └── Return SnackbarView
   
2. MiniAppSnackbar.dismiss()
   └── SnackbarState.dismiss()
       └── Ocultar snackbar current
       └── Show next in cola
   
3. MiniAppSnackbar.executeAction(action)
   └── SnackbarActionManager.execute(action)
       └── Run action
       └── Close snackbar
```

## Components

### MiniAppSnackbar

```kotlin
class MiniAppSnackbar(
    private val renderer: SnackbarRenderer,
    private val state: SnackbarState,
    private val actionManager: SnackbarActionManager,
    private val queue: SnackbarQueue
) {
    /**
     * Reveals a snackbar.
     */
    @Composable
    fun Show(snackbar: MiniAppSnackbarData) {
        renderer.Show(snackbar)
    }
    
    /**
     * Discards the snackbar current.
     */
    fun dismiss() {
        state.dismiss()
        queue.next()?.let { show(it) }
    }
    
    /**
     * Runs a snackbar action.
     */
    fun executeAction(action: SnackbarAction) {
        actionManager.execute(action)
        dismiss()
    }
    
    /**
     * Checks if there is a snackbar visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
    
    /**
     * Clears the cola snackbars.
     */
    fun clear() {
        queue.clear()
        state.dismiss()
    }
}
```

### SnackbarRenderer

```kotlin
class SnackbarRenderer {
    
    @Composable
    fun Show(snackbar: MiniAppSnackbarData) {
        val snackbarHostState = remember { SnackbarHostState() }
        
        LaunchedEffect(snackbar) {
            val result = snackbarHostState.showSnackbar(
                message = snackbar.message,
                actionLabel = snackbar.actionLabel,
                duration = when (snackbar.duration) {
                    SnackbarDuration.Short -> SnackbarDuration.Short
                    SnackbarDuration.Long -> SnackbarDuration.Long
                    SnackbarDuration.Indefinite -> SnackbarDuration.Indefinite
                }
            )
            
            when (result) {
                SnackbarResult.ActionPerformed -> {
                    // Run action
                }
                SnackbarResult.Dismissed -> {
                    // Descartado
                }
            }
        }
        
        SnackbarHost(hostState = snackbarHostState)
    }
}

data class MiniAppSnackbarData(
    val message: String,
    val actionLabel: String? = null,
    val duration: SnackbarDuration = SnackbarDuration.Short,
    val action: SnackbarAction? = null
)

data class SnackbarAction(
    val label: String,
    val type: SnackbarActionType,
    val value: String? = null
)

enum class SnackbarActionType {
    NAVIGATE,
    REFRESH,
    CUSTOM
}
```

### SnackbarState

```kotlin
class SnackbarState {
    private var snackbar: MiniAppSnackbarData? = null
    private var isVisible = false
    
    fun show(snackbar: MiniAppSnackbarData) {
        this.snackbar = snackbar
        isVisible = true
    }
    
    fun dismiss() {
        snackbar = null
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
    
    fun getSnackbar(): MiniAppSnackbarData? {
        return snackbar
    }
}
```

### SnackbarActionManager

```kotlin
class SnackbarActionManager(
    private val navController: NavController
) {
    fun execute(action: SnackbarAction) {
        when (action.type) {
            SnackbarActionType.NAVIGATE -> navController.navigate(action.value ?: "")
            SnackbarActionType.REFRESH -> { /* Recargar */ }
            SnackbarActionType.CUSTOM -> { /* Action custom */ }
        }
    }
}
```

### SnackbarQueue

```kotlin
class SnackbarQueue {
    private val queue = mutableListOf<MiniAppSnackbarData>()
    
    fun add(snackbar: MiniAppSnackbarData) {
        queue.add(snackbar)
    }
    
    fun next(): MiniAppSnackbarData? {
        return if (queue.isNotEmpty()) queue.removeAt(0) else null
    }
    
    fun clear() {
        queue.clear()
    }
    
    fun isEmpty(): Boolean {
        return queue.isEmpty()
    }
}
```

## UI integration

```kotlin
@Composable
fun SnackbarScreen(
    viewModel: SnackbarViewModel = koinViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        // Content
    }
}
```

## Error handling

```kotlin
sealed class SnackbarException(message: String) : Exception(message) {
    class InvalidSnackbar(message: String) : SnackbarException(message)
    class ActionFailed(message: String) : SnackbarException(message)
    class QueueFull(message: String) : SnackbarException(message)
}
```

## Performance

### Objetivos

- **Shown:** < 16ms
- **Action:** < 10ms
- **Cola:** < 1ms

### Optimizations

1. **efficient cola** - cola in memory
2. **conditional rendering** - only render if is visible
3. **automatic timeout** - discard automatically

## Security

1. **snackbar validation** - snackbar valid
2. **Validation action** - action valid
3. **HTML escape** - avoid XSS in messages

## Next steps

1. Implement `MiniAppSnackbar`
2. Implement `SnackbarRenderer`
3. Implement `SnackbarState`
4. Implement `SnackbarActionManager`
5. Implement `SnackbarQueue`
6. Tests unitarios
