# Diseño: MiniAppBadge

## Visión general

El MiniAppBadge es el componente que gestiona los badges de las mini-apps. Proporciona indicadores numéricos o de punto sobre iconos.

## Responsabilidades

1. **Renderizar** badges definidos en YAML
2. **Gestionar** valores de badge
3. **Mostrar** badges sobre iconos
4. **Notificar** cambios de badge

## Arquitectura

```
MiniAppBadge
├── BadgeRenderer (renderizador de badges)
├── BadgeState (estado de badge)
├── BadgeCounter (contador de badges)
└── BadgeNotifier (notificador de badges)
```

## Flujo de badge

```
1. MiniAppBadge.render(count, config)
   └── BadgeRenderer.render(count, config)
       └── Mostrar badge
       └── Aplicar estilo
       └── Retornar BadgeView
   
2. MiniAppBadge.setCount(count)
   └── BadgeState.setCount(count)
       └── Establecer contador
       └── Notificar cambio
   
3. MiniAppBadge.increment()
   └── BadgeCounter.increment()
       └── Incrementar contador
       └── Notificar cambio
```

## Componentes

### MiniAppBadge

```kotlin
class MiniAppBadge(
    private val renderer: BadgeRenderer,
    private val state: BadgeState,
    private val counter: BadgeCounter,
    private val notifier: BadgeNotifier
) {
    /**
     * Renderiza un badge.
     */
    @Composable
    fun Render(count: Int, config: BadgeConfig? = null) {
        renderer.Render(count, config)
    }
    
    /**
     * Establece el contador del badge.
     */
    fun setCount(count: Int) {
        state.setCount(count)
        notifier.notifyChanged(count)
    }
    
    /**
     * Incrementa el contador del badge.
     */
    fun increment() {
        counter.increment()
        notifier.notifyChanged(counter.getCount())
    }
    
    /**
     * Decrementa el contador del badge.
     */
    fun decrement() {
        counter.decrement()
        notifier.notifyChanged(counter.getCount())
    }
    
    /**
     * Obtiene el contador actual.
     */
    fun getCount(): Int {
        return state.getCount()
    }
    
    /**
     * Limpia el contador.
     */
    fun clear() {
        state.clear()
        notifier.notifyChanged(0)
    }
}

data class BadgeConfig(
    val maxCount: Int = 99,
    val showZero: Boolean = false,
    val position: BadgePosition = BadgePosition.TOP_END
)

enum class BadgePosition {
    TOP_START,
    TOP_END,
    BOTTOM_START,
    BOTTOM_END
}
```

### BadgeRenderer

```kotlin
class BadgeRenderer {
    
    @Composable
    fun Render(count: Int, config: BadgeConfig?) {
        val showBadge = count > 0 || (config?.showZero == true && count == 0)
        
        if (showBadge) {
            Box {
                // Badge
                Surface(
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.TopEnd),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = formatCount(count, config?.maxCount ?: 99),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
    
    private fun formatCount(count: Int, maxCount: Int): String {
        return if (count > maxCount) "$maxCount+" else count.toString()
    }
}
```

### BadgeState

```kotlin
class BadgeState {
    private var count = 0
    
    fun setCount(count: Int) {
        this.count = count
    }
    
    fun getCount(): Int {
        return count
    }
    
    fun clear() {
        count = 0
    }
}
```

### BadgeCounter

```kotlin
class BadgeCounter(
    private val state: BadgeState
) {
    fun increment() {
        state.setCount(state.getCount() + 1)
    }
    
    fun decrement() {
        state.setCount(maxOf(0, state.getCount() - 1))
    }
    
    fun getCount(): Int {
        return state.getCount()
    }
}
```

### BadgeNotifier

```kotlin
class BadgeNotifier {
    
    fun notifyChanged(count: Int) {
        // Notificar cambio de contador
    }
}
```

## Integración con UI

```kotlin
@Composable
fun BadgeScreen(
    viewModel: BadgeViewModel = koinViewModel()
) {
    val count by viewModel.count.collectAsState()
    
    Box {
        Icon(
            imageVector = Icons.Default.Notifications,
            contentDescription = "Notifications"
        )
        
        MiniAppBadge.Render(count)
    }
}
```

## Manejo de errores

```kotlin
sealed class BadgeException(message: String) : Exception(message) {
    class InvalidCount(message: String) : BadgeException(message)
    class Overflow(message: String) : BadgeException(message)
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

1. **Validación de contador** — contador válido
2. **Límite de contador** — contador >= 0
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppBadge`
2. Implementar `BadgeRenderer`
3. Implementar `BadgeState`
4. Implementar `BadgeCounter`
5. Implementar `BadgeNotifier`
6. Tests unitarios
