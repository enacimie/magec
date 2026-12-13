# Design: MiniAppLifecycle

## Overview

The MiniAppLifecycle component manages the mini-app life cycle. It defines the states a mini-app goes through (not installed, installed, active, disabled, updating, etc.) and the transitions between them.

## Responsibilities

1. **Define** the states of a mini-app
2. **Manage** the transitions between states
3. **Notify** change state
4. **Persist** the current state

## States

```
NOT_INSTALLED → INSTALLING → INSTALLED → ACTIVATING → ACTIVE
                                           ↓
                                       DEACTIVATING → INSTALLED
                                           ↓
                                       UPDATING → INSTALLED
                                           ↓
                                       UNINSTALLING → NOT_INSTALLED
```

## Components

### MiniAppLifecycle

```kotlin
class MiniAppLifecycle(
    private val registry: MiniAppRegistry,
    private val manager: MiniAppManager
) {
    private val _states = MutableStateFlow<Map<String, MiniAppState>>(emptyMap())
    val states: StateFlow<Map<String, MiniAppState>> = _states.asStateFlow()
    
    /**
     * Returns the state of the mini-app.
     */
    fun getState(miniAppId: String): MiniAppState {
        return _states.value[miniAppId] ?: MiniAppState.NOT_INSTALLED
    }
    
    /**
     * Checks if a mini-app is in a state specific.
     */
    fun isInState(miniAppId: String, state: MiniAppState): Boolean {
        return getState(miniAppId) == state
    }
    
    /**
     * Installs a mini-app.
     */
    suspend fun install(miniAppId: String) {
        transition(miniAppId, MiniAppState.INSTALLING)
        
        try {
            manager.install(miniAppId)
            transition(miniAppId, MiniAppState.INSTALLED)
        } catch (e: Exception) {
            transition(miniAppId, MiniAppState.NOT_INSTALLED)
            throw e
        }
    }
    
    /**
     * Enables a mini-app.
     */
    fun activete(miniAppId: String) {
        transition(miniAppId, MiniAppState.ACTIVATING)
        registry.toggle(miniAppId)
        transition(miniAppId, MiniAppState.ACTIVE)
    }
    
    /**
     * Disables a mini-app.
     */
    fun deactivete(miniAppId: String) {
        transition(miniAppId, MiniAppState.DEACTIVATING)
        registry.toggle(miniAppId)
        transition(miniAppId, MiniAppState.INSTALLED)
    }
    
    /**
     * Updates a mini-app.
     */
    suspend fun update(miniAppId: String) {
        transition(miniAppId, MiniAppState.UPDATING)
        
        try {
            manager.update(miniAppId)
            transition(miniAppId, MiniAppState.INSTALLED)
        } catch (e: Exception) {
            transition(miniAppId, MiniAppState.INSTALLED)
            throw e
        }
    }
    
    /**
     * Uninstalls a mini-app.
     */
    suspend fun uninstall(miniAppId: String) {
        transition(miniAppId, MiniAppState.UNINSTALLING)
        
        try {
            manager.uninstall(miniAppId)
            transition(miniAppId, MiniAppState.NOT_INSTALLED)
        } catch (e: Exception) {
            transition(miniAppId, MiniAppState.INSTALLED)
            throw e
        }
    }
    
    /**
     * Transitions a mini-app to a new state.
     */
    private fun transition(miniAppId: String, newState: MiniAppState) {
        val current = _states.value.toMutableMap()
        current[miniAppId] = newState
        _states.value = current
    }
}
```

### MiniAppState

```kotlin
enum class MiniAppState {
    NOT_INSTALLED,
    INSTALLING,
    INSTALLED,
    ACTIVATING,
    ACTIVE,
    DEACTIVATING,
    UPDATING,
    UNINSTALLING
}
```

## UI integration

```kotlin
@Composable
fun MiniAppDetailScreen(
    miniAppId: String,
    viewModel: MiniAppDetailViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    
    when (state) {
        MiniAppState.NOT_INSTALLED -> {
            InstallButton(onClick = { viewModel.install() })
        }
        MiniAppState.INSTALLING -> {
            LoadingButton(text = "Instalando...")
        }
        MiniAppState.INSTALLED -> {
            ActivateButton(onClick = { viewModel.activete() })
        }
        MiniAppState.ACTIVATING -> {
            LoadingButton(text = "Activando...")
        }
        MiniAppState.ACTIVE -> {
            DeactiveteButton(onClick = { viewModel.deactivete() })
        }
        MiniAppState.DEACTIVATING -> {
            LoadingButton(text = "Desactivendo...")
        }
        MiniAppState.UPDATING -> {
            LoadingButton(text = "Actualizando...")
        }
        MiniAppState.UNINSTALLING -> {
            LoadingButton(text = "Desinstalando...")
        }
    }
}
```

## Error handling

```kotlin
sealed class LifecycleException(message: String) : Exception(message) {
    class InvalidTransition(message: String) : LifecycleException(message)
    class StateNotFound(message: String) : LifecycleException(message)
    class TransitionFailed(message: String) : LifecycleException(message)
}
```

## Performance

### Objetivos

- **State transition:** < 5ms
- **Notification:** < 1ms
- **Persistencia:** < 10ms

### Optimizations

1. **StateFlow** - state reactive efficient
2. **atomic transitions** - without states inconsistent
3. **asynchronous persistencia** - do not block the UI

## Security

1. **transitions validation** - only transitions valid
2. **time limit** - timeout in operations long
3. **Rollback** - revertir in error case

## Next steps

1. Implement `MiniAppLifecycle`
2. Integrate with `MiniAppManager`
3. Integrate with UI
4. Tests unitarios
