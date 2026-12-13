# Design: MiniAppCarousel

## Overview

The MiniAppCarousel manages the carousels for mini-apps. It provides carousels with auto-play, indicators and gestures.

## Responsibilities

1. **Render** carousels defined in YAML
2. **Manage** auto-play carousel
3. **Show** position indicators
4. **Notify** changes carousel

## Architecture

```
MiniAppCarousel
├── CarouselRenderer (carrusele renderer)
├── CarouselState (state carousel)
├── AutoPlayManager (auto manager-play)
└── CarouselNotifier (carrusele notifier)
```

## Flow carousel

```
1. MiniAppCarousel.render(items, config)
   └── CarouselRenderer.render(items, config)
       └── Show carrusel
       └── Configure auto-play
       └── Return CarouselView
   
2. MiniAppCarousel.next()
   └── CarouselState.next()
       └── Advance on the next item
       └── Notify change
   
3. MiniAppCarousel.previous()
   └── CarouselState.previous()
       └── Go back on the item previous
       └── Notify change
```

## Components

### MiniAppCarousel

```kotlin
class MiniAppCarousel(
    private val renderer: CarouselRenderer,
    private val state: CarouselState,
    private val autoPlayManager: AutoPlayManager,
    private val notifier: CarouselNotifier
) {
    /**
     * Renders a carrusel.
     */
    @Composable
    fun Render(items: List<Any>, config: CarouselConfig? = null) {
        renderer.Render(items, config)
    }
    
    /**
     * Advances on the next item.
     */
    fun next() {
        state.next()
        notifier.notifyChanged(state.getCurrentIndex())
    }
    
    /**
     * Goes back on the item previous.
     */
    fun previous() {
        state.previous()
        notifier.notifyChanged(state.getCurrentIndex())
    }
    
    /**
     * Va to an item specific.
     */
    fun goTo(index: Int) {
        state.goTo(index)
        notifier.notifyChanged(index)
    }
    
    /**
     * Starts the auto-play.
     */
    fun startAutoPlay() {
        autoPlayManager.start()
    }
    
    /**
     * Stops the auto-play.
     */
    fun stopAutoPlay() {
        autoPlayManager.stop()
    }
    
    /**
     * Returns the index current.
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
            
            // Indicators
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
        // Notify index change
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class CarouselException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : CarouselException(message)
    class EmptyItems(message: String) : CarouselException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Auto-play:** Configurable
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient auto-play** - auto-play optimized

## Security

1. **index validation** - index valid
2. **items validation** - items non-empty
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppCarousel`
2. Implement `CarouselRenderer`
3. Implement `CarouselState`
4. Implement `AutoPlayManager`
5. Implement `CarouselNotifier`
6. Tests unitarios
