# Diseño: MiniAppDrawer

## Visión general

El MiniAppDrawer es el componente que gestiona los drawers de las mini-apps. Proporciona paneles laterales con navegación y contenido personalizado.

## Responsabilidades

1. **Renderizar** drawers definidos en YAML
2. **Gestionar** apertura y cierre de drawer
3. **Mostrar** contenido de drawer
4. **Notificar** cambios de drawer

## Arquitectura

```
MiniAppDrawer
├── DrawerRenderer (renderizador de drawers)
├── DrawerState (estado de drawer)
├── DrawerAnimationManager (gestor de animación)
└── DrawerNotifier (notificador de drawers)
```

## Flujo de drawer

```
1. MiniAppDrawer.render(content, config)
   └── DrawerRenderer.render(content, config)
       └── Mostrar drawer
       └── Configurar animación
       └── Retornar DrawerView
   
2. MiniAppDrawer.open()
   └── DrawerState.open()
       └── Abrir drawer
       └── Notificar cambio
   
3. MiniAppDrawer.close()
   └── DrawerState.close()
       └── Cerrar drawer
       └── Notificar cambio
```

## Componentes

### MiniAppDrawer

```kotlin
class MiniAppDrawer(
    private val renderer: DrawerRenderer,
    private val state: DrawerState,
    private val animationManager: DrawerAnimationManager,
    private val notifier: DrawerNotifier
) {
    /**
     * Renderiza un drawer.
     */
    @Composable
    fun Render(content: @Composable () -> Unit, config: DrawerConfig? = null) {
        renderer.Render(content, config)
    }
    
    /**
     * Abre el drawer.
     */
    fun open() {
        state.open()
        animationManager.open()
        notifier.notifyOpened()
    }
    
    /**
     * Cierra el drawer.
     */
    fun close() {
        state.close()
        animationManager.close()
        notifier.notifyClosed()
    }
    
    /**
     * Alterna el drawer.
     */
    fun toggle() {
        if (state.isOpen()) {
            close()
        } else {
            open()
        }
    }
    
    /**
     * Verifica si el drawer está abierto.
     */
    fun isOpen(): Boolean {
        return state.isOpen()
    }
}

data class DrawerConfig(
    val width: Dp = 300.dp,
    val elevation: Dp = 16.dp,
    val animationDuration: Int = 300
)
```

### DrawerRenderer

```kotlin
class DrawerRenderer {
    
    @Composable
    fun Render(content: @Composable () -> Unit, config: DrawerConfig?) {
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(config?.width ?: 300.dp)
                ) {
                    content()
                }
            }
        ) {
            // Contenido principal
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                // El contenido principal se renderiza aquí
            }
        }
    }
}
```

### DrawerState

```kotlin
class DrawerState {
    private var isOpen = false
    
    fun open() {
        isOpen = true
    }
    
    fun close() {
        isOpen = false
    }
    
    fun isOpen(): Boolean {
        return isOpen
    }
}
```

### DrawerAnimationManager

```kotlin
class DrawerAnimationManager {
    
    fun open() {
        // Animar apertura
    }
    
    fun close() {
        // Animar cierre
    }
}
```

### DrawerNotifier

```kotlin
class DrawerNotifier {
    
    fun notifyOpened() {
        // Notificar apertura
    }
    
    fun notifyClosed() {
        // Notificar cierre
    }
}
```

## Integración con UI

```kotlin
@Composable
fun DrawerScreen(
    viewModel: DrawerViewModel = koinViewModel()
) {
    val isOpen by viewModel.isOpen.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppDrawer.Render(
        content = {
            // Contenido del drawer
        },
        config = config
    )
}
```

## Manejo de errores

```kotlin
sealed class DrawerException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : DrawerException(message)
    class AnimationFailed(message: String) : DrawerException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Animación:** < 300ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Animación eficiente** — animación optimizada
3. **Renderizado condicional** — solo renderizar si está abierto

## Seguridad

1. **Validación de configuración** — configuración válida
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppDrawer`
2. Implementar `DrawerRenderer`
3. Implementar `DrawerState`
4. Implementar `DrawerAnimationManager`
5. Implementar `DrawerNotifier`
6. Tests unitarios
