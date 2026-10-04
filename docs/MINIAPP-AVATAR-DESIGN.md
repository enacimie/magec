# Diseño: MiniAppAvatar

## Visión general

El MiniAppAvatar es el componente que gestiona los avatares de las mini-apps. Proporciona avatares circulares con imagen o iniciales.

## Responsabilidades

1. **Renderizar** avatares definidos en YAML
2. **Gestionar** imagen de avatar
3. **Mostrar** iniciales si no hay imagen
4. **Notificar** cambios de avatar

## Arquitectura

```
MiniAppAvatar
├── AvatarRenderer (renderador de avatares)
├── AvatarState (estado de avatar)
├── AvatarImageLoader (cargador de imágenes)
└── AvatarNotifier (notificador de avatares)
```

## Flujo de avatar

```
1. MiniAppAvatar.render(config)
   └── AvatarRenderer.render(config)
       └── Cargar imagen
       └── Mostrar avatar
       └── Retornar AvatarView
   
2. MiniAppAvatar.setImage(url)
   └── AvatarState.setImage(url)
       └── Establecer imagen
       └── Notificar cambio
```

## Componentes

### MiniAppAvatar

```kotlin
class MiniAppAvatar(
    private val renderer: AvatarRenderer,
    private val state: AvatarState,
    private val imageLoader: AvatarImageLoader,
    private val notifier: AvatarNotifier
) {
    /**
     * Renderiza un avatar.
     */
    @Composable
    fun Render(config: AvatarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Establece la imagen del avatar.
     */
    fun setImage(url: String) {
        state.setImage(url)
        notifier.notifyChanged(url)
    }
    
    /**
     * Obtiene la imagen del avatar.
     */
    fun getImage(): String? {
        return state.getImage()
    }
    
    /**
     * Obtiene las iniciales del avatar.
     */
    fun getInitials(name: String): String {
        return state.getInitials(name)
    }
    
    /**
     * Carga la imagen del avatar.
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
        // Cargar imagen desde URL
        return null
    }
}
```

### AvatarNotifier

```kotlin
class AvatarNotifier {
    
    fun notifyChanged(imageUrl: String) {
        // Notificar cambio de imagen
    }
}
```

## Integración con UI

```kotlin
@Composable
fun AvatarScreen(
    viewModel: AvatarViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppAvatar.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class AvatarException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : AvatarException(message)
    class ImageLoadFailed(message: String) : AvatarException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Carga de imagen:** < 100ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de imagen** — imagen en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de URL** — URL válida
2. **Límite de tamaño** — imagen < 5MB
3. **HTTPS** — solo conexiones seguras

## Próximos pasos

1. Implementar `MiniAppAvatar`
2. Implementar `AvatarRenderer`
3. Implementar `AvatarState`
4. Implementar `AvatarImageLoader`
5. Implementar `AvatarNotifier`
6. Tests unitarios
