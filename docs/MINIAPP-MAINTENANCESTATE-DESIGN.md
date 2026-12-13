# Design: MiniAppMaintenanceState

## Overview

The MiniAppMaintenanceState manages the maintenance states for mini-apps. It provides maintenance screens with messages and time estimado.

## Responsibilities

1. **Render** maintenance states defined in YAML
2. **Show** maintenance message
3. **Manage** maintenance time
4. **Notify** maintenance changes

## Architecture

```
MiniAppMaintenanceState
├── MaintenanceStateRenderer (state renderer)
├── MaintenanceState (maintenance state)
├── MaintenanceManager (maintenance manager)
└── MaintenanceStateNotifier (state notifier)
```

## Flow maintenance state

```
1. MiniAppMaintenanceState.render(config)
   └── MaintenanceStateRenderer.render(config)
       └── Show maintenance message
       └── Show time estimado
       └── Return MaintenanceStateView
   
2. MiniAppMaintenanceState.checkStatus()
   └── MaintenanceManager.check()
       └── Check maintenance state
       └── Return Boolean
```

## Components

### MiniAppMaintenanceState

```kotlin
class MiniAppMaintenanceState(
    private val renderer: MaintenanceStateRenderer,
    private val state: MaintenanceState,
    private val manager: MaintenanceManager,
    private val notifier: MaintenanceStateNotifier
) {
    /**
     * Renders a maintenance state.
     */
    @Composable
    fun Render(config: MaintenanceStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Checks the maintenance state.
     */
    suspend fun checkStatus(): Boolean {
        return manager.check()
    }
    
    /**
     * Returns the maintenance message.
     */
    fun getMessage(): String {
        return state.getMessage()
    }
    
    /**
     * Sets the maintenance message.
     */
    fun setMessage(message: String) {
        state.setMessage(message)
        notifier.notifyChanged(message)
    }
    
    /**
     * Checks if is in maintenance.
     */
    fun isUnderMaintenance(): Boolean {
        return state.isUnderMaintenance()
    }
}

data class MaintenanceStateConfig(
    val showEstimatedTime: Boolean = true
}
```

### MaintenanceStateRenderer

```kotlin
class MaintenanceStateRenderer {
    
    @Composable
    fun Render(config: MaintenanceStateConfig?) {
        val showEstimatedTime = config?.showEstimatedTime ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Icon(
                imageVector = Icons.Default.Build,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Title
            Text(
                text = "Scheduled maintenance",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Message
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "We are making improvements for you. Check back soon.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Time estimado
            if (showEstimatedTime) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Estimated time: 30 minutes",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
```

### MaintenanceState

```kotlin
class MaintenanceState {
    private var isUnderMaintenance = false
    private var message = ""
    
    fun setUnderMaintenance(underMaintenance: Boolean) {
        isUnderMaintenance = underMaintenance
    }
    
    fun isUnderMaintenance(): Boolean {
        return isUnderMaintenance
    }
    
    fun setMessage(message: String) {
        this.message = message
    }
    
    fun getMessage(): String {
        return message
    }
}
```

### MaintenanceManager

```kotlin
class MaintenanceManager(
    private val httpClient: HttpClient
) {
    suspend fun check(): Boolean {
        // Check maintenance state
        return false
    }
}
```

### MaintenanceStateNotifier

```kotlin
class MaintenanceStateNotifier {
    
    fun notifyChanged(message: String) {
        // Notify maintenance change
    }
}
```

## UI integration

```kotlin
@Composable
fun MaintenanceStateScreen(
    viewModel: MaintenanceStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isUnderMaintenance by viewModel.isUnderMaintenance.collectAsState()
    
    if (isUnderMaintenance) {
        MiniAppMaintenanceState.Render(config)
    }
}
```

## Error handling

```kotlin
sealed class MaintenanceStateException(message: String) : Exception(message) {
    class CheckFailed(message: String) : MaintenanceStateException(message)
    class InvalidState(message: String) : MaintenanceStateException(message)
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

1. **Validation state** - state valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppMaintenanceState`
2. Implement `MaintenanceStateRenderer`
3. Implement `MaintenanceState`
4. Implement `MaintenanceManager`
5. Implement `MaintenanceStateNotifier`
6. Tests unitarios
