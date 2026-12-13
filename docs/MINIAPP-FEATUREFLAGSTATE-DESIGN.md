# Design: MiniAppFeatureFlagState

## Overview

The MiniAppFeatureFlagState manages the feature states flags for mini-apps. It provides feature verification flags with fallback and actions.

## Responsibilities

1. **Render** feature states flags defined in YAML
2. **Show** feature state flag
3. **Manage** feature verification flags
4. **Notify** feature changes flags

## Architecture

```
MiniAppFeatureFlagState
├── FeatureFlagStateRenderer (state renderer)
├── FeatureFlagState (feature state flag)
├── FeatureFlagManager (feature manager flags)
└── FeatureFlagStateNotifier (state notifier)
```

## Flow feature state flag

```
1. MiniAppFeatureFlagState.render(flag, config)
   └── FeatureFlagStateRenderer.render(flag, config)
       └── Show feature state flag
       └── Show action
       └── Return FeatureFlagStateView
   
2. MiniAppFeatureFlagState.check(flag)
   └── FeatureFlagManager.check(flag)
       └── Check feature flag
       └── Return Boolean
```

## Components

### MiniAppFeatureFlagState

```kotlin
class MiniAppFeatureFlagState(
    private val renderer: FeatureFlagStateRenderer,
    private val state: FeatureFlagState,
    private val manager: FeatureFlagManager,
    private val notifier: FeatureFlagStateNotifier
) {
    /**
     * Renders a feature state flag.
     */
    @Composable
    fun Render(flag: String, config: FeatureFlagStateConfig? = null) {
        renderer.Render(flag, config)
    }
    
    /**
     * Checks a feature flag.
     */
    suspend fun check(flag: String): Boolean {
        return manager.check(flag)
    }
    
    /**
     * Returns a feature state flag.
     */
    fun isEnabled(flag: String): Boolean {
        return state.isEnabled(flag)
    }
    
    /**
     * Sets a feature state flag.
     */
    fun setEnabled(flag: String, enabled: Boolean) {
        state.setEnabled(flag, enabled)
        notifier.notifyChanged(flag, enabled)
    }
}

data class FeatureFlagStateConfig(
    val showEnableButton: Boolean = true
}
```

### FeatureFlagStateRenderer

```kotlin
class FeatureFlagStateRenderer {
    
    @Composable
    fun Render(flag: String, config: FeatureFlagStateConfig?) {
        val showEnableButton = config?.showEnableButton ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "New feature available",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Message
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This feature is available in your account. Enable it to start using it.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // activete Action
            if (showEnableButton) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* Activate feature flag */ }
                ) {
                    Text("Enable feature")
                }
            }
        }
    }
}
```

### FeatureFlagState

```kotlin
class FeatureFlagState {
    private val enabledFlags = mutableSetOf<String>()
    
    fun setEnabled(flag: String, enabled: Boolean) {
        if (enabled) {
            enabledFlags.add(flag)
        } else {
            enabledFlags.remove(flag)
        }
    }
    
    fun isEnabled(flag: String): Boolean {
        return enabledFlags.contains(flag)
    }
}
```

### FeatureFlagManager

```kotlin
class FeatureFlagManager(
    private val httpClient: HttpClient
) {
    suspend fun check(flag: String): Boolean {
        // Check feature flag
        return false
    }
}
```

### FeatureFlagStateNotifier

```kotlin
class FeatureFlagStateNotifier {
    
    fun notifyChanged(flag: String, enabled: Boolean) {
        // Notify feature change flag
    }
}
```

## UI integration

```kotlin
@Composable
fun FeatureFlagStateScreen(
    viewModel: FeatureFlagStateViewModel = koinViewModel()
) {
    val flag by viewModel.flag.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppFeatureFlagState.Render(flag, config)
}
```

## Error handling

```kotlin
sealed class FeatureFlagStateException(message: String) : Exception(message) {
    class CheckFailed(message: String) : FeatureFlagStateException(message)
    class InvalidFlag(message: String) : FeatureFlagStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Verification:** < 100ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient verification** - verification optimized
3. **efficient notification** - notification optimized

## Security

1. **flag validation** - flag valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppFeatureFlagState`
2. Implement `FeatureFlagStateRenderer`
3. Implement `FeatureFlagState`
4. Implement `FeatureFlagManager`
5. Implement `FeatureFlagStateNotifier`
6. Tests unitarios
