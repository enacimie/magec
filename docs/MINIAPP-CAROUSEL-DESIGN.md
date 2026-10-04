# Diseño: MiniAppCarousel

## Visión general

El MiniAppCarousel es el componente que gestiona los carruseles de las mini-apps. Proporciona carruseles con auto-play, indicadores y gestos.

## Responsabilidades

1. **Renderizar** carruseles definidos en YAML
2. **Gestionar** auto-play de carrusel
3. **Mostrar** indicadores de posición
4. **Notificar** cambios de carrusel

## Arquitectura

```
MiniAppCarousel
├── CarouselRenderer (renderizador de carruseles)
├── CarouselState (estado de carrusel)
├── AutoPlayManager (gestor de auto-play)
└── CarouselNotifier (notificador de carruseles)
```

## Flujo de carrusel

```
1. MiniAppCarousel.render(items, config)
   └── CarouselRenderer.render(items, config)
       └── Mostrar carrusel
       └── Configurar auto-play
       └── Retornar CarouselView
   
2. MiniAppCarousel.next()
   └── CarouselState.next()
       └── Avanzar al siguiente ítem
       └── Notificar cambio
   
3. MiniAppCarousel.previous()
   └── CarouselState.previous()
       └── Retroceder al ítem anterior
       └── Notificar cambio
```

## Componentes

### MiniAppCarousel

```kotlin
class MiniAppCarousel(
    private val renderer: CarouselRenderer,
    private val state: CarouselState,
    private val autoPlayManager: AutoPlayManager,
    private val notifier: CarouselNotifier
) {
    /**
     * Renderiza un carrusel.
     */
    @Composable
    fun Render(items: List<Any>, config: CarouselConfig? = null) {
        renderer.Render(items, config)
    }
    
    /**
     * Avanza al siguiente ítem.
     */
    fun next() {
        state.next()
        notifier.notifyChanged(state.getCurrentIndex())
    }
    
    /**
     * Retrocede al ítem anterior.
     */
    fun previous() {
        state.previous()
        notifier.notifyChanged(state.getCurrentIndex())
    }
    
    /**
     * Va a un ítem específico.
     */
    fun goTo(index: Int) {
        state.goTo(index)
        notifier.notifyChanged(index)
    }
    
    /**
     * Inicia el auto-play.
     */
    fun startAutoPlay() {
        autoPlayManager.start()
    }
    
    /**
     * Detiene el auto-play.
     */
    fun stopAutoPlay() {
        autoPlayManager.stop()
    }
    
    /**
     * Obtiene el índice actual.
     */
    fun getCurrentIndex(): Int {
        return state.getCurrentIndex()
    }
}

data class CarouselConfig(
    val autoPlay: Boolean = false,
    val autoPlayInterval: Long = 3000,
    val showIndicators: Boolean = true,
    val infiniteLoop: Boolean = true
)
```

### CarouselRenderer

```kotlin
class CarouselRenderer {
    
    @Composable
    fun Render(items: List<Any>, config: CarouselConfig?) {
        val pagerState = rememberPagerState(pageCount = { items.size })
        
        Column {
            // Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Item ${page + 1}",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            }
            
            // Indicadores
            if (config?.showIndicators == true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    items.forEachIndexed { index, _ ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == pagerState.currentPage)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }
            }
        }
    }
}
```

### CarouselState

```kotlin
class CarouselState {
    private var currentIndex = 0
    
    fun next() {
        currentIndex++
    }
    
    fun previous() {
        currentIndex--
    }
    
    fun goTo(index: Int) {
        currentIndex = index
    }
    
    fun getCurrentIndex(): Int {
        return currentIndex
    }
}
```

### AutoPlayManager

```kotlin
class AutoPlayManager {
    private var job: Job? = null
    
    fun start(interval: Long = 3000, onTick: () -> Unit) {
        job = CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                delay(interval)
                onTick()
            }
        }
    }
    
    fun stop() {
        job?.cancel()
    }
}
```

### CarouselNotifier

```kotlin
class CarouselNotifier {
    
    fun notifyChanged(index: Int) {
        // Notificar cambio de índice
    }
}
```

## Integración con UI

```kotlin
@Composable
fun CarouselScreen(
    viewModel: CarouselViewModel = koinViewModel()
) {
    val items by viewModel.items.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppCarousel.Render(items, config)
}
```

## Manejo de errores

```kotlin
sealed class CarouselException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : CarouselException(message)
    class EmptyItems(message: String) : CarouselException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Auto-play:** Configurable
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Auto-play eficiente** — auto-play optimizado

## Seguridad

1. **Validación de índice** — índice válido
2. **Validación de ítems** — ítems no vacíos
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppCarousel`
2. Implementar `CarouselRenderer`
3. Implementar `CarouselState`
4. Implementar `AutoPlayManager`
5. Implementar `CarouselNotifier`
6. Tests unitarios
