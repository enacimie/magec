# Design: MiniAppCard

## Overview

The MiniAppCard manages the cards for mini-apps. It provides cards with image, title, description and actions.

## Responsibilities

1. **Render** cards defined in YAML
2. **Show** image, title and description
3. **Manage** card actions
4. **Handle** clicks in card

## Architecture

```
MiniAppCard
├── CardRenderer (card renderer)
├── CardImageLoader (loader of images)
├── CardActionManager (manager actions)
└── CardLayoutManager (layout manager)
```

## card Flow

```
1. MiniAppCard.render(item, screen)
   └── CardRenderer.render(item, screen)
       └── Load image
       └── Show title
       └── Show description
       └── Show actions
       └── Return CardView
   
2. MiniAppCard.executeAction(action)
   └── CardActionManager.execute(action)
       └── Navigate
       └── Edit
       └── Delete
```

## Components

### MiniAppCard

```kotlin
class MiniAppCard(
    private val renderer: CardRenderer,
    private val imageLoader: CardImageLoader,
    private val actionManager: CardActionManager,
    private val layoutManager: CardLayoutManager
) {
    /**
     * Renders a card.
     */
    @Composable
    fun Render(item: Any, screen: Screen) {
        renderer.Render(item, screen)
    }
    
    /**
     * Runs a card action.
     */
    fun executeAction(action: CardAction) {
        actionManager.execute(action)
    }
    
    /**
     * Loads a card image.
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
                .clickable { /* Navigate to detail */ }
        ) {
            Column {
                // Image
                screen.items?.image?.let { imageUrl ->
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
                
                // Content
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    // Title
                    Text(
                        text = getFieldValue(item, screen.items?.title ?: ""),
                        style = MaterialTheme.typography.titleMedium
                    )
                    
                    // Description
                    screen.items?.subtitle?.let { subtitle ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = getFieldValue(item, subtitle),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    // Actions
                    screen.actions?.let { actions ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Row {
                            actions.forEach { action ->
                                TextButton(
                                    onClick = { /* Run action */ }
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
        // Load image from URL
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
            CardActionType.DELETE -> { /* Delete */ }
            CardActionType.SHARE -> { /* Sharing */ }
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

## UI integration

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

## Error handling

```kotlin
sealed class CardException(message: String) : Exception(message) {
    class RenderFailed(message: String) : CardException(message)
    class ImageLoadFailed(message: String) : CardException(message)
    class ActionFailed(message: String) : CardException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **image loads:** < 100ms
- **Action:** < 10ms

### Optimizations

1. **Cache of images** - images in memory
2. **lazy loading** - load only cards visibles
3. **efficient rendering** - render only changes

## Security

1. **Validation data** - data valid
2. **URL validation** - URL valid
3. **HTML escape** - avoid XSS in content

## Next steps

1. Implement `MiniAppCard`
2. Implement `CardRenderer`
3. Implement `CardImageLoader`
4. Implement `CardActionManager`
5. Implement `CardLayoutManager`
6. Tests unitarios
