# Design: MiniAppTutorialState

## Overview

The MiniAppTutorialState manages the tutorial states for mini-apps. It provides tutoriales interactive with steps and actions.

## Responsibilities

1. **Render** tutorial states defined in YAML
2. **Show** tutorial steps
3. **Manage** tutorial progress
4. **Notify** tutorial changes

## Architecture

```
MiniAppTutorialState
├── TutorialStateRenderer (state renderer)
├── TutorialState (tutorial state)
├── TutorialManager (tutorial manager)
└── TutorialStateNotifier (state notifier)
```

## Flow tutorial state

```
1. MiniAppTutorialState.render(steps, config)
   └── TutorialStateRenderer.render(steps, config)
       └── Show paso current
       └── Show progress
       └── Show action
       └── Return TutorialStateView
   
2. MiniAppTutorialState.next()
   └── TutorialManager.next()
       └── Advance on the next paso
       └── Return Boolean
```

## Components

### MiniAppTutorialState

```kotlin
class MiniAppTutorialState(
    private val renderer: TutorialStateRenderer,
    private val state: TutorialState,
    private val manager: TutorialManager,
    private val notifier: TutorialStateNotifier
) {
    /**
     * Renders a tutorial state.
     */
    @Composable
    fun Render(steps: List<TutorialStep>, config: TutorialStateConfig? = null) {
        renderer.Render(steps, config)
    }
    
    /**
     * Advances on the next paso.
     */
    fun next(): Boolean {
        return manager.next()
    }
    
    /**
     * Goes back on the paso previous.
     */
    fun previous(): Boolean {
        return manager.previous()
    }
    
    /**
     * Returns the paso current.
     */
    fun getCurrentStep(): Int {
        return state.getCurrentStep()
    }
    
    /**
     * Returns the steps total.
     */
    fun getTotalSteps(): Int {
        return state.getTotalSteps()
    }
    
    /**
     * Checks if the tutorial is complete.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class TutorialStep(
    val title: String,
    val description: String,
    val target: String? = null
)

data class TutorialStateConfig(
    val showSkipButton: Boolean = true,
    val showProgressIndicator: Boolean = true
}
```

### TutorialStateRenderer

```kotlin
class TutorialStateRenderer {
    
    @Composable
    fun Render(steps: List<TutorialStep>, config: TutorialStateConfig?) {
        val showSkipButton = config?.showSkipButton ?: true
        val showProgressIndicator = config?.showProgressIndicator ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // progress Indicator
            if (showProgressIndicator) {
                LinearProgressIndicator(
                    progress = { 0.5f },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            // Title
            Text(
                text = "Tutorial",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            
            // Description
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Learn how to use the app with this interactive tutorial.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Actions
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Next */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Next")
            }
            
            if (showSkipButton) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { /* Saltar */ }
                ) {
                    Text("Saltar tutorial")
                }
            }
        }
    }
}
```

### TutorialState

```kotlin
class TutorialState {
    private var currentStep = 0
    private var totalSteps = 1
    
    fun setCurrentStep(step: Int) {
        currentStep = step
    }
    
    fun getCurrentStep(): Int {
        return currentStep
    }
    
    fun setTotalSteps(steps: Int) {
        totalSteps = steps
    }
    
    fun getTotalSteps(): Int {
        return totalSteps
    }
    
    fun isComplete(): Boolean {
        return currentStep >= totalSteps
    }
}
```

### TutorialManager

```kotlin
class TutorialManager(
    private val state: TutorialState
) {
    fun next(): Boolean {
        if (state.getCurrentStep() < state.getTotalSteps()) {
            state.setCurrentStep(state.getCurrentStep() + 1)
            return true
        }
        return false
    }
    
    fun previous(): Boolean {
        if (state.getCurrentStep() > 0) {
            state.setCurrentStep(state.getCurrentStep() - 1)
            return true
        }
        return false
    }
}
```

### TutorialStateNotifier

```kotlin
class TutorialStateNotifier {
    
    fun notifyChanged(step: Int) {
        // Notify paso change
    }
}
```

## UI integration

```kotlin
@Composable
fun TutorialStateScreen(
    viewModel: TutorialStateViewModel = koinViewModel()
) {
    val steps by viewModel.steps.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppTutorialState.Render(steps, config)
}
```

## Error handling

```kotlin
sealed class TutorialStateException(message: String) : Exception(message) {
    class InvalidStep(message: String) : TutorialStateException(message)
    class NavigationFailed(message: String) : TutorialStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Navigation:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **paso validation** - paso valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppTutorialState`
2. Implement `TutorialStateRenderer`
3. Implement `TutorialState`
4. Implement `TutorialManager`
5. Implement `TutorialStateNotifier`
6. Tests unitarios
