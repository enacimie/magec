# Diseño: MiniAppFab

## Visión general

El MiniAppFab es el componente que gestiona los FABs de las mini-apps. Proporciona botones de acción flotantes con diferentes estilos y posiciones.

## Responsabilidades

1. **Renderizar** FABs definidos en YAML
2. **Gestionar** visibilidad de FAB
3. **Mostrar** FABs con diferentes estilos
4. **Notificar** cambios de FAB

## Arquitectura

```
MiniAppFab
├── FabRenderer (renderizador de FABs)
├── FabState (estado de FAB)
├── FabActionManager (gestor de acciones)
└── FabNotifier (notificador de FABs)
```

## Flujo de FAB

```
1. MiniAppFab.render(config)
   └── FabRenderer.render(config)
       └── Mostrar FAB
       └── Aplicar estilo
       └── Retornar FabView
   
2. MiniAppFab.execute(action)
   └── FabActionManager.execute(action)
       └── Navegar
       └── Crear
       └── Personalizado
```

## Componentes

### MiniAppFab

```kotlin
class MiniAppFab(
    private val renderer: FabRenderer,
    private val state: FabState,
    private val actionManager: FabActionManager,
    private val notifier: FabNotifier
) {
    /**
     * Renderiza un FAB.
     */
    @Composable
    fun Render(config: FabConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Ejecuta la acción del FAB.
     */
    fun execute(action: FabAction) {
        actionManager.execute(action)
    }
    
    /**
     * Muestra el FAB.
     */
    fun show() {
        state.show()
        notifier.notifyShown()
    }
    
    /**
     * Oculta el FAB.
     */
    fun hide() {
        state.hide()
        notifier.notifyHidden()
    }
    
    /**
     * Verifica si el FAB está visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}

data class FabConfig(
    val icon: String = "add",
    val label: String? = null,
    val position: FabPosition = FabPosition.END,
    val size: FabSize = FabSize.NORMAL
)

enum class FabPosition {
    START,
    END,
    CENTER
}

enum class FabSize {
    SMALL,
    NORMAL,
    LARGE
}

data class FabAction(
    val type: FabActionType,
    val route: String? = null
)

enum class FabActionType {
    NAVIGATE,
    CREATE,
    CUSTOM
}
```

### FabRenderer

```kotlin
class FabRenderer {
    
    @Composable
    fun Render(config: FabConfig?) {
        val icon = config?.icon ?: "add"
        val label = config?.label
        val position = config?.position ?: FabPosition.END
        val size = config?.size ?: FabSize.NORMAL
        
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = when (position) {
                FabPosition.START -> Alignment.BottomStart
                FabPosition.END -> Alignment.BottomEnd
                FabPosition.CENTER -> Alignment.BottomCenter
            }
        ) {
            when (size) {
                FabSize.SMALL -> SmallFloatingActionButton(
                    onClick = { /* Ejecutar acción */ }
                ) {
                    Icon(
                        imageVector = getIcon(icon),
                        contentDescription = label
                    )
                }
                FabSize.NORMAL -> FloatingActionButton(
                    onClick = { /* Ejecutar acción */ }
                ) {
                    Icon(
                        imageVector = getIcon(icon),
                        contentDescription = label
                    )
                }
                FabSize.LARGE -> LargeFloatingActionButton(
                    onClick = { /* Ejecutar acción */ }
                ) {
                    Icon(
                        imageVector = getIcon(icon),
                        contentDescription = label,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "add" -> Icons.Default.Add
            "edit" -> Icons.Default.Edit
            "delete" -> Icons.Default.Delete
            "share" -> Icons.Default.Share
            "search" -> Icons.Default.Search
            "settings" -> Icons.Default.Settings
            else -> Icons.Default.Add
        }
    }
}
```

### FabState

```kotlin
class FabState {
    private var isVisible = false
    
    fun show() {
        isVisible = true
    }
    
    fun hide() {
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
}
```

### FabActionManager

```kotlin
class FabActionManager(
    private val navController: NavController
) {
    fun execute(action: FabAction) {
        when (action.type) {
            FabActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            FabActionType.CREATE -> { /* Crear */ }
            FabActionType.CUSTOM -> { /* Personalizado */ }
        }
    }
}
```

### FabNotifier

```kotlin
class FabNotifier {
    
    fun notifyShown() {
        // Notificar que el FAB se mostró
    }
    
    fun notifyHidden() {
        // Notificar que el FAB se ocultó
    }
}
```

## Integración con UI

```kotlin
@Composable
fun FabScreen(
    viewModel: FabViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible) {
        MiniAppFab.Render(config)
    }
}
```

## Manejo de errores

```kotlin
sealed class FabException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : FabException(message)
    class ActionFailed(message: String) : FabException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Acción:** < 10ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado condicional** — solo renderizar si está visible
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de configuración** — configuración válida
2. **Validación de acción** — acción válida
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppFab`
2. Implementar `FabRenderer`
3. Implementar `FabState`
4. Implementar `FabActionManager`
5. Implementar `FabNotifier`
6. Tests unitarios
