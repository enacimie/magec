# Diseño: MiniAppCard

## Visión general

El MiniAppCard es el componente que gestiona las tarjetas de las mini-apps. Proporciona tarjetas con imagen, título, descripción y acciones.

## Responsabilidades

1. **Renderizar** tarjetas definidas en YAML
2. **Mostrar** imagen, título y descripción
3. **Gestionar** acciones de tarjeta
4. **Manejar** clics en tarjeta

## Arquitectura

```
MiniAppCard
├── CardRenderer (renderizador de tarjetas)
├── CardImageLoader (cargador de imágenes)
├── CardActionManager (gestor de acciones)
└── CardLayoutManager (gestor de layout)
```

## Flujo de tarjeta

```
1. MiniAppCard.render(item, screen)
   └── CardRenderer.render(item, screen)
       └── Cargar imagen
       └── Mostrar título
       └── Mostrar descripción
       └── Mostrar acciones
       └── Retornar CardView
   
2. MiniAppCard.executeAction(action)
   └── CardActionManager.execute(action)
       └── Navegar
       └── Editar
       └── Eliminar
```

## Componentes

### MiniAppCard

```kotlin
class MiniAppCard(
    private val renderer: CardRenderer,
    private val imageLoader: CardImageLoader,
    private val actionManager: CardActionManager,
    private val layoutManager: CardLayoutManager
) {
    /**
     * Renderiza una tarjeta.
     */
    @Composable
    fun Render(item: Any, screen: Screen) {
        renderer.Render(item, screen)
    }
    
    /**
     * Ejecuta una acción de tarjeta.
     */
    fun executeAction(action: CardAction) {
        actionManager.execute(action)
    }
    
    /**
     * Carga la imagen de una tarjeta.
     */
    suspend fun loadImage(url: String): ImageBitmap? {
        return imageLoader.load(url)
    }
}
```

### CardRenderer

```kotlin
class CardRenderer {
    
    @Composable
    fun Render(item: Any, screen: Screen) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .clickable { /* Navegar a detalle */ }
        ) {
            Column {
                // Imagen
                screen.items?.image?.let { imageUrl ->
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
                
                // Contenido
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    // Título
                    Text(
                        text = getFieldValue(item, screen.items?.title ?: ""),
                        style = MaterialTheme.typography.titleMedium
                    )
                    
                    // Descripción
                    screen.items?.subtitle?.let { subtitle ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = getFieldValue(item, subtitle),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    // Acciones
                    screen.actions?.let { actions ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Row {
                            actions.forEach { action ->
                                TextButton(
                                    onClick = { /* Ejecutar acción */ }
                                ) {
                                    Text(action.label ?: "")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    
    private fun getFieldValue(item: Any, field: String): String {
        return ""
    }
}
```

### CardImageLoader

```kotlin
class CardImageLoader(
    private val context: Context
) {
    suspend fun load(url: String): ImageBitmap? {
        // Cargar imagen desde URL
        return null
    }
}
```

### CardActionManager

```kotlin
class CardActionManager(
    private val navController: NavController
) {
    fun execute(action: CardAction) {
        when (action.type) {
            CardActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            CardActionType.EDIT -> navController.navigate("edit/${action.value}")
            CardActionType.DELETE -> { /* Eliminar */ }
            CardActionType.SHARE -> { /* Compartir */ }
        }
    }
}

data class CardAction(
    val label: String?,
    val type: CardActionType,
    val route: String? = null,
    val value: String? = null
)

enum class CardActionType {
    NAVIGATE,
    EDIT,
    DELETE,
    SHARE
}
```

### CardLayoutManager

```kotlin
class CardLayoutManager {
    
    fun getLayoutType(): CardLayoutType {
        return CardLayoutType.VERTICAL
    }
}

enum class CardLayoutType {
    VERTICAL,
    HORIZONTAL,
    GRID
}
```

## Integración con UI

```kotlin
@Composable
fun CardScreen(
    viewModel: CardViewModel = koinViewModel()
) {
    val items by viewModel.items.collectAsState()
    
    LazyColumn {
        items(items) { item ->
            MiniAppCard.Render(item, screen)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class CardException(message: String) : Exception(message) {
    class RenderFailed(message: String) : CardException(message)
    class ImageLoadFailed(message: String) : CardException(message)
    class ActionFailed(message: String) : CardException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Carga de imagen:** < 100ms
- **Acción:** < 10ms

### Optimizaciones

1. **Caché de imágenes** — imágenes en memoria
2. **Lazy loading** — cargar solo tarjetas visibles
3. **Renderizado eficiente** — renderizar solo cambios

## Seguridad

1. **Validación de datos** — datos válidos
2. **Validación de URL** — URL válida
3. **Escape de HTML** — evitar XSS en contenido

## Próximos pasos

1. Implementar `MiniAppCard`
2. Implementar `CardRenderer`
3. Implementar `CardImageLoader`
4. Implementar `CardActionManager`
5. Implementar `CardLayoutManager`
6. Tests unitarios
