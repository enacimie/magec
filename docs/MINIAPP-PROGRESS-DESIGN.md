# Diseño: MiniAppProgress

## Visión general

El MiniAppProgress es el componente que gestiona los indicadores de progreso de las mini-apps. Proporciona barras de progreso lineales y circulares.

## Responsabilidades

1. **Renderizar** indicadores de progreso definidos en YAML
2. **Gestionar** valores de progreso
3. **Mostrar** progreso con etiquetas
4. **Notificar** cambios de progreso

## Arquitectura

```
MiniAppProgress
├── ProgressRenderer (renderizador de progreso)
├── ProgressState (estado de progreso)
├── ProgressCalculator (calculador de progreso)
└── ProgressNotifier (notificador de progreso)
```

## Flujo de progreso

```
1. MiniAppProgress.render(config)
   └── ProgressRenderer.render(config)
       └── Mostrar progreso
       └── Aplicar estilo
       └── Retornar ProgressView
   
2. MiniAppProgress.setProgress(value)
   └── ProgressState.setProgress(value)
       └── Establecer valor
       └── Notificar cambio
```

## Componentes

### MiniAppProgress

```kotlin
class MiniAppProgress(
    private val renderer: ProgressRenderer,
    private val state: ProgressState,
    private val calculator: ProgressCalculator,
    private val notifier: ProgressNotifier
) {
    /**
     * Renderiza un indicador de progreso.
     */
    @Composable
    fun Render(config: ProgressConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Establece el valor de progreso.
     */
    fun setProgress(value: Float) {
        state.setProgress(value)
        notifier.notifyChanged(value)
    }
    
    /**
     * Obtiene el valor de progreso.
     */
    fun getProgress(): Float {
        return state.getProgress()
    }
    
    /**
     * Calcula el porcentaje de progreso.
     */
    fun calculatePercentage(current: Float, total: Float): Float {
        return calculator.calculatePercentage(current, total)
    }
    
    /**
     * Verifica si el progreso está completo.
     */
    fun isComplete(): Boolean {
        return state.getProgress() >= 1f
    }
}

data class ProgressConfig(
    val type: ProgressType = ProgressType.LINEAR,
    val showLabel: Boolean = true,
    val color: Color? = null
)

enum class ProgressType {
    LINEAR,
    CIRCULAR
}
```

### ProgressRenderer

```kotlin
class ProgressRenderer {
    
    @Composable
    fun Render(config: ProgressConfig?) {
        when (config?.type) {
            ProgressType.LINEAR -> LinearProgress(config)
            ProgressType.CIRCULAR -> CircularProgress(config)
            null -> LinearProgress(ProgressConfig())
        }
    }
    
    @Composable
    private fun LinearProgress(config: ProgressConfig?) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            LinearProgressIndicator(
                progress = { 0.5f },
                modifier = Modifier.fillMaxWidth(),
                color = config?.color ?: MaterialTheme.colorScheme.primary
            )
            
            if (config?.showLabel == true) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "50%",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
    
    @Composable
    private fun CircularProgress(config: ProgressConfig?) {
        Box(
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { 0.5f },
                color = config?.color ?: MaterialTheme.colorScheme.primary
            )
            
            if (config?.showLabel == true) {
                Text(
                    text = "50%",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
```

### ProgressState

```kotlin
class ProgressState {
    private var progress: Float = 0f
    
    fun setProgress(progress: Float) {
        this.progress = progress.coerceIn(0f, 1f)
    }
    
    fun getProgress(): Float {
        return progress
    }
    
    fun clear() {
        progress = 0f
    }
}
```

### ProgressCalculator

```kotlin
class ProgressCalculator {
    
    fun calculatePercentage(current: Float, total: Float): Float {
        return if (total > 0) (current / total).coerceIn(0f, 1f) else 0f
    }
}
```

### ProgressNotifier

```kotlin
class ProgressNotifier {
    
    fun notifyChanged(progress: Float) {
        // Notificar cambio de progreso
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val progress by viewModel.progress.collectAsState()
    
    MiniAppProgress.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class ProgressException(message: String) : Exception(message) {
    class InvalidValue(message: String) : ProgressException(message)
    class Overflow(message: String) : ProgressException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Actualización:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de valor** — valor entre 0 y 1
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppProgress`
2. Implementar `ProgressRenderer`
3. Implementar `ProgressState`
4. Implementar `ProgressCalculator`
5. Implementar `ProgressNotifier`
6. Tests unitarios
