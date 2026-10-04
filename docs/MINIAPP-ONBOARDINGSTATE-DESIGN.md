# Diseño: MiniAppOnboardingState

## Visión general

El MiniAppOnboardingState es el componente que gestiona los estados de onboarding de las mini-apps. Proporciona flujos de onboarding con pasos y acciones.

## Responsabilidades

1. **Renderizar** estados de onboarding definidos en YAML
2. **Mostrar** pasos de onboarding
3. **Gestionar** progreso de onboarding
4. **Notificar** cambios de onboarding

## Arquitectura

```
MiniAppOnboardingState
├── OnboardingStateRenderer (renderador de estados)
├── OnboardingState (estado de onboarding)
├── OnboardingManager (gestor de onboarding)
└── OnboardingStateNotifier (notificador de estados)
```

## Flujo de estado de onboarding

```
1. MiniAppOnboardingState.render(steps, config)
   └── OnboardingStateRenderer.render(steps, config)
       └── Mostrar paso actual
       └── Mostrar progreso
       └── Mostrar acción
       └── Retornar OnboardingStateView
   
2. MiniAppOnboardingState.next()
   └── OnboardingManager.next()
       └── Avanzar al siguiente paso
       └── Retornar Boolean
```

## Componentes

### MiniAppOnboardingState

```kotlin
class MiniAppOnboardingState(
    private val renderer: OnboardingStateRenderer,
    private val state: OnboardingState,
    private val manager: OnboardingManager,
    private val notifier: OnboardingStateNotifier
) {
    /**
     * Renderiza un estado de onboarding.
     */
    @Composable
    fun Render(steps: List<OnboardingStep>, config: OnboardingStateConfig? = null) {
        renderer.Render(steps, config)
    }
    
    /**
     * Avanza al siguiente paso.
     */
    fun next(): Boolean {
        return manager.next()
    }
    
    /**
     * Retrocede al paso anterior.
     */
    fun previous(): Boolean {
        return manager.previous()
    }
    
    /**
     * Obtiene el paso actual.
     */
    fun getCurrentStep(): Int {
        return state.getCurrentStep()
    }
    
    /**
     * Obtiene el total de pasos.
     */
    fun getTotalSteps(): Int {
        return state.getTotalSteps()
    }
    
    /**
     * Verifica si el onboarding está completo.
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
            // Indicador de progreso
            if (showProgressIndicator) {
                LinearProgressIndicator(
                    progress = { 0.5f },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            // Título
            Text(
                text = "Bienvenido",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            
            // Descripción
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Descubre todas las funciones de la app.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Acciones
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Siguiente */ },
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
        // Notificar cambio de paso
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class OnboardingStateException(message: String) : Exception(message) {
    class InvalidStep(message: String) : OnboardingStateException(message)
    class NavigationFailed(message: String) : OnboardingStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Navegación:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de paso** — paso válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppOnboardingState`
2. Implementar `OnboardingStateRenderer`
3. Implementar `OnboardingState`
4. Implementar `OnboardingManager`
5. Implementar `OnboardingStateNotifier`
6. Tests unitarios
