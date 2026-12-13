# Design: MiniAppOnboardingState

## Overview

The MiniAppOnboardingState manages the onboarding states for mini-apps. It provides onboarding flujos with steps and actions.

## Responsibilities

1. **Render** onboarding states defined in YAML
2. **Show** onboarding steps
3. **Manage** onboarding progress
4. **Notify** onboarding changes

## Architecture

```
MiniAppOnboardingState
├── OnboardingStateRenderer (state renderer)
├── OnboardingState (onboarding state)
├── OnboardingManager (onboarding manager)
└── OnboardingStateNotifier (state notifier)
```

## Flow onboarding state

```
1. MiniAppOnboardingState.render(steps, config)
   └── OnboardingStateRenderer.render(steps, config)
       └── Show paso current
       └── Show progress
       └── Show action
       └── Return OnboardingStateView
   
2. MiniAppOnboardingState.next()
   └── OnboardingManager.next()
       └── Advance on the next paso
       └── Return Boolean
```

## Components

### MiniAppOnboardingState

```kotlin
class MiniAppOnboardingState(
    private val renderer: OnboardingStateRenderer,
    private val state: OnboardingState,
    private val manager: OnboardingManager,
    private val notifier: OnboardingStateNotifier
) {
    /**
     * Renders an onboarding state.
     */
    @Composable
    fun Render(steps: List<OnboardingStep>, config: OnboardingStateConfig? = null) {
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
     * Checks if the onboarding is complete.
     */
    fun isComplete(): Boolean {
        return state.isComplete()
    }
}

data class OnboardingStep(
    val title: String,
    val description: String,
    val image: String? = null
)

data class OnboardingStateConfig(
    val showSkipButton: Boolean = true,
    val showProgressIndicator: Boolean = true
}
```

### OnboardingStateRenderer

```kotlin
class OnboardingStateRenderer {
    
    @Composable
    fun Render(steps: List<OnboardingStep>, config: OnboardingStateConfig?) {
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
                text = "Bienvenido",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            
            // Description
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Discover all the app features.",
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
                Text("Comenzar")
            }
            
            if (showSkipButton) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { /* Saltar */ }
                ) {
                    Text("Saltar")
                }
            }
        }
    }
}
```

### OnboardingState

```kotlin
class OnboardingState {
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

### OnboardingManager

```kotlin
class OnboardingManager(
    private val state: OnboardingState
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

### OnboardingStateNotifier

```kotlin
class OnboardingStateNotifier {
    
    fun notifyChanged(step: Int) {
        // Notify paso change
    }
}
```

## UI integration

```kotlin
@Composable
fun OnboardingStateScreen(
    viewModel: OnboardingStateViewModel = koinViewModel()
) {
    val steps by viewModel.steps.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppOnboardingState.Render(steps, config)
}
```

## Error handling

```kotlin
sealed class OnboardingStateException(message: String) : Exception(message) {
    class InvalidStep(message: String) : OnboardingStateException(message)
    class NavigationFailed(message: String) : OnboardingStateException(message)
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

1. Implement `MiniAppOnboardingState`
2. Implement `OnboardingStateRenderer`
3. Implement `OnboardingState`
4. Implement `OnboardingManager`
5. Implement `OnboardingStateNotifier`
6. Tests unitarios
