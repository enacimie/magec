# Diseño: MiniAppTutorialState

## Visión general

El MiniAppTutorialState es el componente que gestiona los estados de tutorial de las mini-apps. Proporciona tutoriales interactivos con pasos y acciones.

## Responsabilidades

1. **Renderizar** estados de tutorial definidos en YAML
2. **Mostrar** pasos de tutorial
3. **Gestionar** progreso de tutorial
4. **Notificar** cambios de tutorial

## Arquitectura

```
MiniAppTutorialState
├── TutorialStateRenderer (renderador de estados)
├── TutorialState (estado de tutorial)
├── TutorialManager (gestor de tutorial)
└── TutorialStateNotifier (notificador de estados)
```

## Flujo de estado de tutorial

```
1. MiniAppTutorialState.render(steps, config)
   └── TutorialStateRenderer.render(steps, config)
       └── Mostrar paso actual
       └── Mostrar progreso
       └── Mostrar acción
       └── Retornar TutorialStateView
   
2. MiniAppTutorialState.next()
   └── TutorialManager.next()
       └── Avanzar al siguiente paso
       └── Retornar Boolean
```

## Componentes

### MiniAppTutorialState

```kotlin
class MiniAppTutorialState(
    private val renderer: TutorialStateRenderer,
    private val state: TutorialState,
    private val manager: TutorialManager,
    private val notifier: TutorialStateNotifier
) {
    /**
     * Renderiza un estado de tutorial.
     */
    @Composable
    fun Render(steps: List<TutorialStep>, config: TutorialStateConfig? = null) {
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
     * Verifica si el tutorial está completo.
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
                text = "Tutorial",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            
            // Descripción
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Aprende a usar la app con este tutorial interactivo.",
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
                Text("Siguiente")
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
        // Notificar cambio de paso
    }
}
```

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class TutorialStateException(message: String) : Exception(message) {
    class InvalidStep(message: String) : TutorialStateException(message)
    class NavigationFailed(message: String) : TutorialStateException(message)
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

1. Implementar `MiniAppTutorialState`
2. Implementar `TutorialStateRenderer`
3. Implementar `TutorialState`
4. Implementar `TutorialManager`
5. Implementar `TutorialStateNotifier`
6. Tests unitarios
