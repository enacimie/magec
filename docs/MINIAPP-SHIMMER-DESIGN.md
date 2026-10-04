# Diseño: MiniAppShimmer

## Visión general

El MiniAppShimmer es el componente que gestiona los efectos shimmer de las mini-apps. Proporciona animaciones de brillo para indicar carga.

## Responsabilidades

1. **Renderizar** efectos shimmer definidos en YAML
2. **Gestionar** animación de shimmer
3. **Mostrar** shimmer con diferentes colores
4. **Notificar** cambios de shimmer

## Arquitectura

```
MiniAppShimmer
├── ShimmerRenderer (renderizador de shimmer)
├── ShimmerState (estado de shimmer)
├── ShimmerAnimationManager (gestor de animación)
└── ShimmerNotifier (notificador de shimmer)
```

## Flujo de shimmer

```
1. MiniAppShimmer.render(config)
   └── ShimmerRenderer.render(config)
       └── Mostrar shimmer
       └── Aplicar animación
       └── Retornar ShimmerView
   
2. MiniAppShimmer.show()
   └── ShimmerState.show()
       └── Mostrar shimmer
       └── Iniciar animación
   
3. MiniAppShimmer.hide()
   └── ShimmerState.hide()
       └── Ocultar shimmer
       └── Detener animación
```

## Componentes

### MiniAppShimmer

```kotlin
class MiniAppShimmer(
    private val renderer: ShimmerRenderer,
    private val state: ShimmerState,
    private val animationManager: ShimmerAnimationManager,
    private val notifier: ShimmerNotifier
) {
    /**
     * Renderiza un efecto shimmer.
     */
    @Composable
    fun Render(config: ShimmerConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Muestra el shimmer.
     */
    fun show() {
        state.show()
        animationManager.start()
        notifier.notifyShown()
    }
    
    /**
     * Oculta el shimmer.
     */
    fun hide() {
        state.hide()
        animationManager.stop()
        notifier.notifyHidden()
    }
    
    /**
     * Verifica si el shimmer está visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}

data class ShimmerConfig(
    val width: Dp? = null,
    val height: Dp? = null,
    val cornerRadius: Dp = 4.dp,
    val baseColor: Color = Color.LightGray,
    val highlightColor: Color = Color.White
)
```

### ShimmerRenderer

```kotlin
class ShimmerRenderer {
    
    @Composable
    fun Render(config: ShimmerConfig?) {
        val width = config?.width ?: 100.dp
        val height = config?.height ?: 20.dp
        val cornerRadius = config?.cornerRadius ?: 4.dp
        val baseColor = config?.baseColor ?: Color.LightGray
        val highlightColor = config?.highlightColor ?: Color.White
        
        val shimmerColors = listOf(
            baseColor,
            highlightColor,
            baseColor
        )
        
        val transition = rememberInfiniteTransition(label = "shimmer")
        val translateAnim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer"
        )
        
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    brush = Brush.linearGradient(
                        colors = shimmerColors,
                        start = Offset(translateAnim, 0f),
                        end = Offset(translateAnim + 500f, 0f)
                    )
                )
        )
    }
}
```

### ShimmerState

```kotlin
class ShimmerState {
    private var isVisible = false
    
    fun show() {
        isVisible = true
    }
    
    fun hide() {
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
}
```

### ShimmerAnimationManager

```kotlin
class ShimmerAnimationManager {
    
    fun start() {
        // Iniciar animación de shimmer
    }
    
    fun stop() {
        // Detener animación de shimmer
    }
}
```

### ShimmerNotifier

```kotlin
class ShimmerNotifier {
    
    fun notifyShown() {
        // Notificar que el shimmer se mostró
    }
    
    fun notifyHidden() {
        // Notificar que el shimmer se ocultó
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ShimmerScreen(
    viewModel: ShimmerViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible) {
        MiniAppShimmer.Render(config)
    }
}
```

## Manejo de errores

```kotlin
sealed class ShimmerException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : ShimmerException(message)
    class AnimationFailed(message: String) : ShimmerException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Animación:** 60fps
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Animación eficiente** — animación optimizada
3. **Renderizado condicional** — solo renderizar si está visible

## Seguridad

1. **Validación de configuración** — configuración válida
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppShimmer`
2. Implementar `ShimmerRenderer`
3. Implementar `ShimmerState`
4. Implementar `ShimmerAnimationManager`
5. Implementar `ShimmerNotifier`
6. Tests unitarios
