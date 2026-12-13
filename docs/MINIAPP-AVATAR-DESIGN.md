# Design: MiniAppAvatar

## Overview

The MiniAppAvatar manages the avatars for mini-apps. It provides avatars circulares with image or initials.

## Responsibilities

1. **Render** avatars defined in YAML
2. **Manage** image avatar
3. **Show** initials if there is no image
4. **Notify** changes avatar

## Architecture

```
MiniAppAvatar
├── AvatarRenderer (avatar renderer)
├── AvatarState (state avatar)
├── AvatarImageLoader (loader of images)
└── AvatarNotifier (avatar notifier)
```

## Flow avatar

```
1. MiniAppAvatar.render(config)
   └── AvatarRenderer.render(config)
       └── Load image
       └── Show avatar
       └── Return AvatarView
   
2. MiniAppAvatar.setImage(url)
   └── AvatarState.setImage(url)
       └── Set image
       └── Notify change
```

## Components

### MiniAppAvatar

```kotlin
class MiniAppAvatar(
    private val renderer: AvatarRenderer,
    private val state: AvatarState,
    private val imageLoader: AvatarImageLoader,
    private val notifier: AvatarNotifier
) {
    /**
     * Renders an avatar.
     */
    @Composable
    fun Render(config: AvatarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Sets the avatar image.
     */
    fun setImage(url: String) {
        state.setImage(url)
        notifier.notifyChanged(url)
    }
    
    /**
     * Returns the avatar image.
     */
    fun getImage(): String? {
        return state.getImage()
    }
    
    /**
     * Returns the avatar initials.
     */
    fun getInitials(name: String): String {
        return state.getInitials(name)
    }
    
    /**
     * Loads the avatar image.
     */
    suspend fun loadImage(url: String): ImageBitmap? {
        return imageLoader.load(url)
    }
}

data class AvatarConfig(
    val size: Dp = 40.dp,
    val imageUrl: String? = null,
    val name: String? = null,
    val backgroundColor: Color? = null,
    val textColor: Color? = null
)
```

### AvatarRenderer

```kotlin
class AvatarRenderer {
    
    @Composable
    fun Render(config: AvatarConfig?) {
        val size = config?.size ?: 40.dp
        val imageUrl = config?.imageUrl
        val name = config?.name
        val backgroundColor = config?.backgroundColor ?: MaterialTheme.colorScheme.primary
        val textColor = config?.textColor ?: MaterialTheme.colorScheme.onPrimary
        
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Avatar",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = getInitials(name ?: ""),
                    style = MaterialTheme.typography.titleMedium,
                    color = textColor
                )
            }
        }
    }
    
    private fun getInitials(name: String): String {
        return name.split(" ")
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercase() }
            .joinToString("")
    }
}
```

### AvatarState

```kotlin
class AvatarState {
    private var imageUrl: String? = null
    
    fun setImage(url: String) {
        imageUrl = url
    }
    
    fun getImage(): String? {
        return imageUrl
    }
    
    fun getInitials(name: String): String {
        return name.split(" ")
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercase() }
            .joinToString("")
    }
}
```

### AvatarImageLoader

```kotlin
class AvatarImageLoader(
    private val context: Context
) {
    suspend fun load(url: String): ImageBitmap? {
        // Load image from URL
        return null
    }
}
```

### AvatarNotifier

```kotlin
class AvatarNotifier {
    
    fun notifyChanged(imageUrl: String) {
        // Notify image change
    }
}
```

## UI integration

```kotlin
@Composable
fun AvatarScreen(
    viewModel: AvatarViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppAvatar.Render(config)
}
```

## Error handling

```kotlin
sealed class AvatarException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : AvatarException(message)
    class ImageLoadFailed(message: String) : AvatarException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **image loads:** < 100ms
- **Notification:** < 1ms

### Optimizations

1. **image cache** - image in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **URL validation** - URL valid
2. **size limit** - image < 5MB
3. **HTTPS** - only conexiones safe

## Next steps

1. Implement `MiniAppAvatar`
2. Implement `AvatarRenderer`
3. Implement `AvatarState`
4. Implement `AvatarImageLoader`
5. Implement `AvatarNotifier`
6. Tests unitarios
