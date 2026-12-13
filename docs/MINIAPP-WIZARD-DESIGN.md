# Design: MiniAppWizard

## Overview

The MiniAppWizard component manages mini-app wizards. It provides a step flow that guides the user through a complex process.

## Responsibilities

1. **Render** asistentes defined in YAML
2. **Manage** the step flow
3. **Validate** data in each paso
4. **Persist** data on exit

## Architecture

```
MiniAppWizard
├── WizardRenderer (asistente renderer)
├── StepManager (step manager)
├── WizardValidator (asistente validator)
└── WizardState (asistente state)
```

## asistente Flow

```
1. MiniAppWizard.render(screen)
   └── WizardRenderer.render(screen)
       └── Show paso current
       └── Apply validaciones
       └── Return WizardView
   
2. MiniAppWizard.nextStep()
   └── StepManager.next()
       └── Validate paso current
       └── Advance on the next paso
       └── Return Boolean
   
3. MiniAppWizard.previousStep()
   └── StepManager.previous()
       └── Go back on the paso previous
       └── Return Boolean
   
4. MiniAppWizard.finish()
   └── WizardState.finish()
       └── Validate all the steps
       └── Persist data
       └── Return Boolean
```

## Components

### MiniAppWizard

```kotlin
class MiniAppWizard(
    private val renderer: WizardRenderer,
    private val stepManager: StepManager,
    private val validator: WizardValidator,
    private val state: WizardState
) {
    /**
     * Renders an asistente.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Advances on the next paso.
     */
    fun nextStep(): Boolean {
        return stepManager.next()
    }
    
    /**
     * Goes back on the paso previous.
     */
    fun previousStep(): Boolean {
        return stepManager.previous()
    }
    
    /**
     * Finaliza the asistente.
     */
    fun finish(): Boolean {
        return state.finish()
    }
    
    /**
     * Returns the paso current.
     */
    fun getCurrentStep(): Int {
        return stepManager.getCurrentStep()
    }
    
    /**
     * Returns the steps total.
     */
    fun getTotalSteps(): Int {
        return stepManager.getTotalSteps()
    }
}
```

### WizardRenderer

```kotlin
class WizardRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        val currentStep = remember { mutableStateOf(0) }
        val steps = screen.steps
        
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // progress Indicator
            LinearProgressIndicator(
                progress = (currentStep.value + 1).toFloat() / steps.size,
                modifier = Modifier.fillMaxWidth()
            )
            
            // paso Content
            Box(
                modifier = Modifier.weight(1f)
            ) {
                val step = steps.entries.elementAtOrNull(currentStep.value)
                step?.let {
                    StepContent(
                        title = it.key,
                        fields = it.value
                    )
                }
            }
            
            // Navigation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (currentStep.value > 0) {
                    Button(
                        onClick = { currentStep.value-- }
                    ) {
                        Text("Previous")
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                
                if (currentStep.value < steps.size - 1) {
                    Button(
                        onClick = { currentStep.value++ }
                    ) {
                        Text("Next")
                    }
                } else {
                    Button(
                        onClick = { /* Exit */ }
                    ) {
                        Text("Finish")
                    }
                }
            }
        }
    }
    
    @Composable
    private fun StepContent(
        title: String,
        fields: List<String>
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            fields.forEach { field ->
                OutlinedTextField(
                    value = "",
                    onValueChange = { },
                    label = { Text(field) },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
```

### StepManager

```kotlin
class StepManager(
    private val screen: Screen
) {
    private var currentStep = 0
    private val steps = screen.steps
    
    fun next(): Boolean {
        if (currentStep < steps.size - 1) {
            currentStep++
            return true
        }
        return false
    }
    
    fun previous(): Boolean {
        if (currentStep > 0) {
            currentStep--
            return true
        }
        return false
    }
    
    fun getCurrentStep(): Int {
        return currentStep
    }
    
    fun getTotalSteps(): Int {
        return steps.size
    }
    
    fun goToStep(step: Int) {
        if (step in 0 until steps.size) {
            currentStep = step
        }
    }
}
```

### WizardValidator

```kotlin
class WizardValidator {
    
    fun validate(state: WizardState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        state.getFields().forEach { (step, fields) ->
            fields.forEach { (field, value) ->
                // Validate each field
            }
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
}
```

### WizardState

```kotlin
class WizardState {
    private val stepData = mutableMapOf<Int, MutableMap<String, Any?>>()
    
    fun setValue(step: Int, field: String, value: Any?) {
        val data = stepData.getOrPut(step) { mutableMapOf() }
        data[field] = value
    }
    
    fun getValue(step: Int, field: String): Any? {
        return stepData[step]?.get(field)
    }
    
    fun getFields(): Map<Int, Map<String, Any?>> {
        return stepData.toMap()
    }
    
    fun finish(): Boolean {
        // Validate and persist
        return true
    }
    
    fun clear() {
        stepData.clear()
    }
}
```

## UI integration

```kotlin
@Composable
fun WizardScreen(
    viewModel: WizardViewModel = koinViewModel()
) {
    val currentStep by viewModel.currentStep.collectAsState()
    val totalSteps by viewModel.totalSteps.collectAsState()
    
    Column {
        // progress Indicator
        LinearProgressIndicator(
            progress = (currentStep + 1).toFloat() / totalSteps,
            modifier = Modifier.fillMaxWidth()
        )
        
        // paso Content
        StepContent(step = currentStep)
        
        // Navigation
        Row {
            Button(
                onClick = { viewModel.previousStep() },
                enabled = currentStep > 0
            ) {
                Text("Previous")
            }
            
            Button(
                onClick = {
                    if (currentStep < totalSteps - 1) {
                        viewModel.nextStep()
                    } else {
                        viewModel.finish()
                    }
                }
            ) {
                Text(if (currentStep < totalSteps - 1) "Next" else "Finish")
            }
        }
    }
}
```

## Error handling

```kotlin
sealed class WizardException(message: String) : Exception(message) {
    class InvalidStep(message: String) : WizardException(message)
    class ValidationFailed(message: String) : WizardException(message)
    class FinishFailed(message: String) : WizardException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Navigation:** < 10ms
- **Validation:** < 10ms

### Optimizations

1. **state cache** - state in memory
2. **incremental validation** - validate only paso current
3. **efficient navigation** - without re-renderizar whole

## Security

1. **Validation data** - validate in each paso
2. **safe persistencia** - data cifrados
3. **error handling** - messages claros

## Next steps

1. Implement `MiniAppWizard`
2. Implement `WizardRenderer`
3. Implement `StepManager`
4. Implement `WizardValidator`
5. Implement `WizardState`
6. Tests unitarios
