# Diseño: MiniAppAppBar

## Visión general

El MiniAppAppBar es el componente que gestiona las barras de aplicación de las mini-apps. Proporciona barras superiores con título, acciones y navegación.

## Responsabilidades

1. **Renderizar** barras de aplicación definidas en YAML
2. **Gestionar** acciones de barra
3. **Mostrar** título y subtítulo
4. **Notificar** cambios de barra

## Arquitectura

```
MiniAppAppBar
├── AppBarRenderer (renderizador de barras)
├── AppBarState (estado de barra)
├── AppBarActionManager (gestor de acciones)
└── AppBarNotifier (notificador de barras)
```

## Flujo de barra

```
1. MiniAppAppBar.render(config)
   └── AppBarRenderer.render(config)
       └── Mostrar barra
       └── Configurar acciones
       └── Retornar AppBarView
   
2. MiniAppAppBar.executeAction(action)
   └── AppBarActionManager.execute(action)
       └── Navegar
       └── Buscar
       └── Personalizado
```

## Componentes

### MiniAppAppBar

```kotlin
class MiniAppAppBar(
    private val renderer: AppBarRenderer,
    private val state: AppBarState,
    private val actionManager: AppBarActionManager,
    private val notifier: AppBarNotifier
) {
    /**
     * Renderiza una barra de aplicación.
     */
    @Composable
    fun Render(config: AppBarConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Ejecuta una acción de barra.
     */
    fun executeAction(action: AppBarAction) {
        actionManager.execute(action)
    }
    
    /**
     * Establece el título de la barra.
     */
    fun setTitle(title: String) {
        state.setTitle(title)
        notifier.notifyTitleChanged(title)
    }
    
    /**
     * Obtiene el título de la barra.
     */
    fun getTitle(): String {
        return state.getTitle()
    }
    
    /**
     * Establece el subtítulo de la barra.
     */
    fun setSubtitle(subtitle: String) {
        state.setSubtitle(subtitle)
        notifier.notifySubtitleChanged(subtitle)
    }
    
    /**
     * Obtiene el subtítulo de la barra.
     */
    fun getSubtitle(): String {
        return state.getSubtitle()
    }
}

data class AppBarConfig(
    val title: String,
    val subtitle: String? = null,
    val showBackButton: Boolean = true,
    val actions: List<AppBarAction> = emptyList()
)

data class AppBarAction(
    val icon: String,
    val label: String,
    val type: AppBarActionType,
    val route: String? = null
)

enum class AppBarActionType {
    NAVIGATE,
    SEARCH,
    SETTINGS,
    CUSTOM
}
```

### AppBarRenderer

```kotlin
class AppBarRenderer {
    
    @Composable
    fun Render(config: AppBarConfig?) {
        val title = config?.title ?: ""
        val subtitle = config?.subtitle
        val showBackButton = config?.showBackButton ?: true
        val actions = config?.actions ?: emptyList()
        
        Column {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge
                        )
                        subtitle?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                navigationIcon = if (showBackButton) {
                    {
                        IconButton(
                            onClick = { /* Navegar atrás */ }
                        ) {
                            Icon(Icons.Default.ArrowBack, "Back")
                        }
                    }
                } else null,
                actions = {
                    actions.forEach { action ->
                        IconButton(
                            onClick = { /* Ejecutar acción */ }
                        ) {
                            Icon(
                                imageVector = getIcon(action.icon),
                                contentDescription = action.label
                            )
                        }
                    }
                }
            )
        }
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "search" -> Icons.Default.Search
            "settings" -> Icons.Default.Settings
            "more" -> Icons.Default.MoreVert
            "share" -> Icons.Default.Share
            "favorite" -> Icons.Default.Favorite
            else -> Icons.Default.Star
        }
    }
}
```

### AppBarState

```kotlin
class AppBarState {
    private var title = ""
    private var subtitle: String? = null
    
    fun setTitle(title: String) {
        this.title = title
    }
    
    fun getTitle(): String {
        return title
    }
    
    fun setSubtitle(subtitle: String) {
        this.subtitle = subtitle
    }
    
    fun getSubtitle(): String? {
        return subtitle
    }
}
```

### AppBarActionManager

```kotlin
class AppBarActionManager(
    private val navController: NavController
) {
    fun execute(action: AppBarAction) {
        when (action.type) {
            AppBarActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            AppBarActionType.SEARCH -> { /* Buscar */ }
            AppBarActionType.SETTINGS -> { /* Configuración */ }
            AppBarActionType.CUSTOM -> { /* Personalizado */ }
        }
    }
}
```

### AppBarNotifier

```kotlin
class AppBarNotifier {
    
    fun notifyTitleChanged(title: String) {
        // Notificar cambio de título
    }
    
    fun notifySubtitleChanged(subtitle: String) {
        // Notificar cambio de subtítulo
    }
}
```

## Integración con UI

```kotlin
@Composable
fun AppBarScreen(
    viewModel: AppBarViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppAppBar.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class AppBarException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : AppBarException(message)
    class ActionFailed(message: String) : AppBarException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Acción:** < 10ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de configuración** — configuración válida
2. **Validación de acción** — acción válida
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppAppBar`
2. Implementar `AppBarRenderer`
3. Implementar `AppBarState`
4. Implementar `AppBarActionManager`
5. Implementar `AppBarNotifier`
6. Tests unitarios
