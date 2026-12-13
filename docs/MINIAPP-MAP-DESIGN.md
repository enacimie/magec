# Design: MiniAppMap

## Overview

The MiniAppMap component manages mini-app maps. It provides map rendering with markers, routes and geolocation.

## Responsibilities

1. **Render** maps defined in YAML
2. **Show** markers in the map
3. **Manage** interaction with the map
4. **Handle** map errors

## Architecture

```
MiniAppMap
├── MapRenderer (map renderer)
├── MarkerManager (marker manager)
├── MapInteractionManager (interaction manager)
└── MapErrorHandler (error handler)
```

## map Flow

```
1. MiniAppMap.render(config)
   └── MapRenderer.render(config)
       └── Inicializar map
       └── Add markers
       └── Configure interaction
       └── Return MapView
   
2. MiniAppMap.addMarker(marker)
   └── MarkerManager.add(marker)
       └── Add marcador on the map
       └── Update view
   
3. MiniAppMap.navigateTo(location)
   └── MapInteractionManager.navigateTo(location)
       └── Centrar map in location
       └── Update view
```

## Components

### MiniAppMap

```kotlin
class MiniAppMap(
    private val renderer: MapRenderer,
    private val markerManager: MarkerManager,
    private val interactionManager: MapInteractionManager,
    private val errorHandler: MapErrorHandler
) {
    /**
     * Renders a map.
     */
    @Composable
    fun Render(config: MapConfig) {
        renderer.Render(config)
    }
    
    /**
     * Adds a marcador on the map.
     */
    fun addMarker(marker: MapMarker) {
        markerManager.add(marker)
    }
    
    /**
     * Navega to a location.
     */
    fun navigateTo(location: LatLng) {
        interactionManager.navigateTo(location)
    }
    
    /**
     * Returns the location current.
     */
    fun getCurrentLocation(): LatLng? {
        return interactionManager.getCurrentLocation()
    }
    
    /**
     * Handles a map error.
     */
    fun handleError(error: String): String {
        return errorHandler.handle(error)
    }
}

data class MapConfig(
    val initialPosition: LatLng = LatLng(0.0, 0.0),
    val zoomLevel: Float = 10f,
    val showUserLocation: Boolean = false,
    val markers: List<MapMarker> = emptyList()
)

data class MapMarker(
    val id: String,
    val position: LatLng,
    val title: String? = null,
    val snippet: String? = null
)

data class LatLng(
    val latitude: Double,
    val longitude: Double
)
```

### MapRenderer

```kotlin
class MapRenderer {
    
    @Composable
    fun Render(config: MapConfig) {
        var isLoading by remember { mutableStateOf(true) }
        var isError by remember { mutableStateOf(false) }
        
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator()
                }
                isError -> {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error loading map",
                        modifier = Modifier.size(48.dp)
                    )
                }
                else -> {
                    // Render map
                    AndroidView(
                        factory = { context ->
                            MapView(context).apply {
                                getMapAsync { googleMap ->
                                    // Configure map
                                    config.markers.forEach { marker ->
                                        googleMap.addMarker(
                                            MarkerOptions()
                                                .position(LatLng(marker.position.latitude, marker.position.longitude))
                                                .title(marker.title)
                                                .snippet(marker.snippet)
                                        )
                                    }
                                    
                                    googleMap.moveCamera(
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(config.initialPosition.latitude, config.initialPosition.longitude),
                                            config.zoomLevel
                                        )
                                    )
                                    
                                    isLoading = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
```

### MarkerManager

```kotlin
class MarkerManager {
    private val markers = mutableMapOf<String, MapMarker>()
    
    fun add(marker: MapMarker) {
        markers[marker.id] = marker
    }
    
    fun remove(markerId: String) {
        markers.remove(markerId)
    }
    
    fun get(markerId: String): MapMarker? {
        return markers[markerId]
    }
    
    fun getAll(): List<MapMarker> {
        return markers.values.toList()
    }
    
    fun clear() {
        markers.clear()
    }
}
```

### MapInteractionManager

```kotlin
class MapInteractionManager {
    private var currentLocation: LatLng? = null
    
    fun navigateTo(location: LatLng) {
        currentLocation = location
    }
    
    fun getCurrentLocation(): LatLng? {
        return currentLocation
    }
    
    fun onMapClick(location: LatLng) {
        // Handle click in map
    }
    
    fun onMarkerClick(markerId: String) {
        // Handle click in marcador
    }
}
```

### MapErrorHandler

```kotlin
class MapErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("network") -> "Network error. Please check your connection."
            error.contains("api_key") -> "Invalid API key."
            error.contains("quota") -> "API quota exceeded."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## UI integration

```kotlin
@Composable
fun MapScreen(
    viewModel: MapViewModel = koinViewModel()
) {
    val mapConfig by viewModel.mapConfig.collectAsState()
    
    MiniAppMap.Render(mapConfig)
}
```

## Error handling

```kotlin
sealed class MapException(message: String) : Exception(message) {
    class RenderFailed(message: String) : MapException(message)
    class MarkerFailed(message: String) : MapException(message)
    class NavigationFailed(message: String) : MapException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 500ms
- **Markers:** < 100ms
- **Navigation:** < 200ms

### Optimizations

1. **map cache** - map in memory
2. **lazy loading** - load only when to needs
3. **Markers eficientes** - markers optimizados

## Security

1. **API validation key** - key valid
2. **use limit** - respetar cuotas
3. **HTTPS** - only conexiones safe

## Next steps

1. Implement `MiniAppMap`
2. Implement `MapRenderer`
3. Implement `MarkerManager`
4. Implement `MapInteractionManager`
5. Implement `MapErrorHandler`
6. Tests unitarios
