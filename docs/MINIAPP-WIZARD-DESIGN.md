# Diseño: MiniAppWizard

## Visión general

El MiniAppWizard es el componente que gestiona los asistentes de las mini-apps. Proporciona un flujo de pasos para guiar al usuario a través de un proceso complejo.

## Responsabilidades

1. **Renderizar** asistentes definidos en YAML
2. **Gestionar** el flujo de pasos
3. **Validar** datos en cada paso
4. **Persistir** datos al finalizar

## Arquitectura

```
MiniAppWizard
├── WizardRenderer (renderizador de asistentes)
├── StepManager (gestor de pasos)
├── WizardValidator (validador de asistentes)
└── WizardState (estado del asistente)
```

## Flujo de asistente

```
1. MiniAppWizard.render(screen)
   └── WizardRenderer.render(screen)
       └── Mostrar paso actual
       └── Aplicar validaciones
       └── Retornar WizardView
   
2. MiniAppWizard.nextStep()
   └── StepManager.next()
       └── Validar paso actual
       └── Avanzar al siguiente paso
       └── Retornar Boolean
   
3. MiniAppWizard.previousStep()
   └── StepManager.previous()
       └── Retroceder al paso anterior
       └── Retornar Boolean
   
4. MiniAppWizard.finish()
   └── WizardState.finish()
       └── Validar todos los pasos
       └── Persistir datos
       └── Retornar Boolean
```

## Componentes

### MiniAppWizard

```kotlin
class MiniAppWizard(
    private val renderer: WizardRenderer,
    private val stepManager: StepManager,
    private val validator: WizardValidator,
    private val state: WizardState
) {
    /**
     * Renderiza un asistente.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Avanza al siguiente paso.
     */
    fun nextStep(): Boolean {
        return stepManager.next()
    }
    
    /**
     * Retrocede al paso anterior.
     */
    fun previousStep(): Boolean {
        return stepManager.previous()
    }
    
    /**
     * Finaliza el asistente.
     */
    fun finish(): Boolean {
        return state.finish()
    }
    
    /**
     * Obtiene el paso actual.
     */
    fun getCurrentStep(): Int {
        return stepManager.getCurrentStep()
    }
    
    /**
     * Obtiene el total de pasos.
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
            // Indicador de progreso
            LinearProgressIndicator(
                progress = (currentStep.value + 1).toFloat() / steps.size,
                modifier = Modifier.fillMaxWidth()
            )
            
            // Contenido del paso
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
            
            // Navegación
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
                        onClick = { /* Finalizar */ }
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
                // Validar cada campo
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
        // Validar y persistir
        return true
    }
    
    fun clear() {
        stepData.clear()
    }
}
```

## Integración con UI

```kotlin
@Composable
fun WizardScreen(
    viewModel: WizardViewModel = koinViewModel()
) {
    val currentStep by viewModel.currentStep.collectAsState()
    val totalSteps by viewModel.totalSteps.collectAsState()
    
    Column {
        // Indicador de progreso
        LinearProgressIndicator(
            progress = (currentStep + 1).toFloat() / totalSteps,
            modifier = Modifier.fillMaxWidth()
        )
        
        // Contenido del paso
        StepContent(step = currentStep)
        
        // Navegación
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

## Manejo de errores

```kotlin
sealed class WizardException(message: String) : Exception(message) {
    class InvalidStep(message: String) : WizardException(message)
    class ValidationFailed(message: String) : WizardException(message)
    class FinishFailed(message: String) : WizardException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Navegación:** < 10ms
- **Validación:** < 10ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Validación incremental** — validar solo paso actual
3. **Navegación eficiente** — sin re-renderizar todo

## Seguridad

1. **Validación de datos** — validar en cada paso
2. **Persistencia segura** — datos cifrados
3. **Manejo de errores** — mensajes claros

## Próximos pasos

1. Implementar `MiniAppWizard`
2. Implementar `WizardRenderer`
3. Implementar `StepManager`
4. Implementar `WizardValidator`
5. Implementar `WizardState`
6. Tests unitarios
