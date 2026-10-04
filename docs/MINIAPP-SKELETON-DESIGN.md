# Diseño: MiniAppSkeleton

## Visión general

El MiniAppSkeleton es el componente que gestiona los skeletons de las mini-apps. Proporciona placeholders animados mientras se carga el contenido.

## Responsabilidades

1. **Renderizar** skeletons definidos en YAML
2. **Gestionar** animación de skeletons
3. **Mostrar** skeletons con diferentes formas
4. **Notificar** cambios de skeleton

## Arquitectura

```
MiniAppSkeleton
├── SkeletonRenderer (renderizador de skeletons)
├── SkeletonState (estado de skeleton)
├── SkeletonAnimationManager (gestor de animación)
└── SkeletonNotifier (notificador de skeletons)
```

## Flujo de skeleton

```
1. MiniAppSkeleton.render(config)
   └── SkeletonRenderer.render(config)
       └── Mostrar skeleton
       └── Aplicar animación
       └── Retornar SkeletonView
   
2. MiniAppSkeleton.show()
   └── SkeletonState.show()
       └── Mostrar skeleton
       └── Iniciar animación
   
3. MiniAppSkeleton.hide()
   └── SkeletonState.hide()
       └── Ocultar skeleton
       └── Detener animación
```

## Componentes

### MiniAppSkeleton

```kotlin
class MiniAppSkeleton(
    private val renderer: SkeletonRenderer,
    private val state: SkeletonState,
    private val animationManager: SkeletonAnimationManager,
    private val notifier: SkeletonNotifier
) {
    /**
     * Renderiza un skeleton.
     */
    @Composable
    fun Render(config: SkeletonConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Muestra el skeleton.
     */
    fun show() {
        state.show()
        animationManager.start()
        notifier.notifyShown()
    }
    
    /**
     * Oculta el skeleton.
     */
    fun hide() {
        state.hide()
        animationManager.stop()
        notifier.notifyHidden()
    }
    
    /**
     * Verifica si el skeleton está visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}

data class SkeletonConfig(
    val shape: SkeletonShape = SkeletonShape.RECTANGLE,
    val width: Dp? = null,
    val height: Dp? = null,
    val cornerRadius: Dp = 4.dp
)

enum class SkeletonShape {
    RECTANGLE,
    CIRCLE,
    TEXT
}
```

### SkeletonRenderer

```kotlin
class SkeletonRenderer {
    
    @Composable
    fun Render(config: SkeletonConfig?) {
        val shape = config?.shape ?: SkeletonShape.RECTANGLE
        val width = config?.width ?: 100.dp
        val height = config?.height ?: 20.dp
        val cornerRadius = config?.cornerRadius ?: 4.dp
        
        when (shape) {
            SkeletonShape.RECTANGLE -> RectangleSkeleton(width, height, cornerRadius)
            SkeletonShape.CIRCLE -> CircleSkeleton(width)
            SkeletonShape.TEXT -> TextSkeleton(width, height)
        }
    }
    
    @Composable
    private fun RectangleSkeleton(width: Dp, height: Dp, cornerRadius: Dp) {
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(cornerRadius))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    }
    
    @Composable
    private fun CircleSkeleton(size: Dp) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    }
    
    @Composable
    private fun TextSkeleton(width: Dp, height: Dp) {
        Column {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(height)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
```

### SkeletonState

```kotlin
class SkeletonState {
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

### SkeletonAnimationManager

```kotlin
class SkeletonAnimationManager {
    
    fun start() {
        // Iniciar animación de skeleton
    }
    
    fun stop() {
        // Detener animación de skeleton
    }
}
```

### SkeletonNotifier

```kotlin
class SkeletonNotifier {
    
    fun notifyShown() {
        // Notificar que el skeleton se mostró
    }
    
    fun notifyHidden() {
        // Notificar que el skeleton se ocultó
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SkeletonScreen(
    viewModel: SkeletonViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible) {
        MiniAppSkeleton.Render(config)
    }
}
```

## Manejo de errores

```kotlin
sealed class SkeletonException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : SkeletonException(message)
    class AnimationFailed(message: String) : SkeletonException(message)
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

1. Implementar `MiniAppSkeleton`
2. Implementar `SkeletonRenderer`
3. Implementar `SkeletonState`
4. Implementar `SkeletonAnimationManager`
5. Implementar `SkeletonNotifier`
6. Tests unitarios
