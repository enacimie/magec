# Diseño: MiniAppMap

## Visión general

El MiniAppMap es el componente que gestiona los mapas de las mini-apps. Proporciona renderizado de mapas con marcadores, rutas y geolocalización.

## Responsabilidades

1. **Renderizar** mapas definidos en YAML
2. **Mostrar** marcadores en el mapa
3. **Gestionar** interacción con el mapa
4. **Manejar** errores de mapa

## Arquitectura

```
MiniAppMap
├── MapRenderer (renderizador de mapas)
├── MarkerManager (gestor de marcadores)
├── MapInteractionManager (gestor de interacción)
└── MapErrorHandler (manejador de errores)
```

## Flujo de mapa

```
1. MiniAppMap.render(config)
   └── MapRenderer.render(config)
       └── Inicializar mapa
       └── Añadir marcadores
       └── Configurar interacción
       └── Retornar MapView
   
2. MiniAppMap.addMarker(marker)
   └── MarkerManager.add(marker)
       └── Añadir marcador al mapa
       └── Actualizar vista
   
3. MiniAppMap.navigateTo(location)
   └── MapInteractionManager.navigateTo(location)
       └── Centrar mapa en ubicación
       └── Actualizar vista
```

## Componentes

### MiniAppMap

```kotlin
class MiniAppMap(
    private val renderer: MapRenderer,
    private val markerManager: MarkerManager,
    private val interactionManager: MapInteractionManager,
    private val errorHandler: MapErrorHandler
) {
    /**
     * Renderiza un mapa.
     */
    @Composable
    fun Render(config: MapConfig) {
        renderer.Render(config)
    }
    
    /**
     * Añade un marcador al mapa.
     */
    fun addMarker(marker: MapMarker) {
        markerManager.add(marker)
    }
    
    /**
     * Navega a una ubicación.
     */
    fun navigateTo(location: LatLng) {
        interactionManager.navigateTo(location)
    }
    
    /**
     * Obtiene la ubicación actual.
     */
    fun getCurrentLocation(): LatLng? {
        return interactionManager.getCurrentLocation()
    }
    
    /**
     * Maneja un error de mapa.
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
                    // Renderizar mapa
                    AndroidView(
                        factory = { context ->
                            MapView(context).apply {
                                getMapAsync { googleMap ->
                                    // Configurar mapa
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
        // Manejar clic en mapa
    }
    
    fun onMarkerClick(markerId: String) {
        // Manejar clic en marcador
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

## Integración con UI

```kotlin
@Composable
fun MapScreen(
    viewModel: MapViewModel = koinViewModel()
) {
    val mapConfig by viewModel.mapConfig.collectAsState()
    
    MiniAppMap.Render(mapConfig)
}
```

## Manejo de errores

```kotlin
sealed class MapException(message: String) : Exception(message) {
    class RenderFailed(message: String) : MapException(message)
    class MarkerFailed(message: String) : MapException(message)
    class NavigationFailed(message: String) : MapException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 500ms
- **Marcadores:** < 100ms
- **Navegación:** < 200ms

### Optimizaciones

1. **Caché de mapa** — mapa en memoria
2. **Lazy loading** — cargar solo cuando se necesita
3. **Marcadores eficientes** — marcadores optimizados

## Seguridad

1. **Validación de API key** — key válida
2. **Límite de uso** — respetar cuotas
3. **HTTPS** — solo conexiones seguras

## Próximos pasos

1. Implementar `MiniAppMap`
2. Implementar `MapRenderer`
3. Implementar `MarkerManager`
4. Implementar `MapInteractionManager`
5. Implementar `MapErrorHandler`
6. Tests unitarios
