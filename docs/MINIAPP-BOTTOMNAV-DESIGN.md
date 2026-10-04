# Diseño: MiniAppBottomNavigation

## Visión general

El MiniAppBottomNavigation es el componente que gestiona la navegación inferior de las mini-apps. Proporciona navegación con iconos, etiquetas y badges.

## Responsabilidades

1. **Renderizar** navegación inferior definida en YAML
2. **Gestionar** selección de navegación
3. **Mostrar** badges en navegación
4. **Notificar** cambios de navegación

## Arquitectura

```
MiniAppBottomNavigation
├── BottomNavRenderer (renderizador de navegación)
├── BottomNavState (estado de navegación)
├── BottomNavBadgeManager (gestor de badges)
└── BottomNavNotifier (notificador de navegación)
```

## Flujo de navegación

```
1. MiniAppBottomNavigation.render(items, config)
   └── BottomNavRenderer.render(items, config)
       └── Mostrar navegación
       └── Configurar badges
       └── Retornar BottomNavView
   
2. MiniAppBottomNavigation.select(index)
   └── BottomNavState.select(index)
       └── Establecer selección
       └── Notificar cambio
```

## Componentes

### MiniAppBottomNavigation

```kotlin
class MiniAppBottomNavigation(
    private val renderer: BottomNavRenderer,
    private val state: BottomNavState,
    private val badgeManager: BottomNavBadgeManager,
    private val notifier: BottomNavNotifier
) {
    /**
     * Renderiza una navegación inferior.
     */
    @Composable
    fun Render(items: List<BottomNavItem>, config: BottomNavConfig? = null) {
        renderer.Render(items, config)
    }
    
    /**
     * Selecciona un ítem de navegación.
     */
    fun select(index: Int) {
        state.select(index)
        notifier.notifyChanged(index)
    }
    
    /**
     * Obtiene el ítem seleccionado.
     */
    fun getSelectedIndex(): Int {
        return state.getSelectedIndex()
    }
    
    /**
     * Verifica si un ítem está seleccionado.
     */
    fun isSelected(index: Int): Boolean {
        return state.isSelected(index)
    }
    
    /**
     * Establece el badge de un ítem.
     */
    fun setBadge(index: Int, count: Int) {
        badgeManager.setBadge(index, count)
        notifier.notifyBadgeChanged(index, count)
    }
    
    /**
     * Limpia el badge de un ítem.
     */
    fun clearBadge(index: Int) {
        badgeManager.clearBadge(index)
        notifier.notifyBadgeChanged(index, 0)
    }
}

data class BottomNavItem(
    val title: String,
    val icon: String,
    val route: String,
    val badge: Int? = null
)

data class BottomNavConfig(
    val showLabels: Boolean = true,
    val showBadges: Boolean = true
)
```

### BottomNavRenderer

```kotlin
class BottomNavRenderer {
    
    @Composable
    fun Render(items: List<BottomNavItem>, config: BottomNavConfig?) {
        val selectedIndex = remember { mutableStateOf(0) }
        
        NavigationBar {
            items.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = selectedIndex.value == index,
                    onClick = { selectedIndex.value = index },
                    icon = {
                        Box {
                            Icon(
                                imageVector = getIcon(item.icon),
                                contentDescription = item.title
                            )
                            
                            // Badge
                            if (config?.showBadges == true && item.badge != null && item.badge > 0) {
                                Badge(
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = if (item.badge > 99) "99+" else item.badge.toString()
                                    )
                                }
                            }
                        }
                    },
                    label = if (config?.showLabels == true) {
                        { Text(item.title) }
                    } else null
                )
            }
        }
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "home" -> Icons.Default.Home
            "search" -> Icons.Default.Search
            "settings" -> Icons.Default.Settings
            "person" -> Icons.Default.Person
            else -> Icons.Default.Star
        }
    }
}
```

### BottomNavState

```kotlin
class BottomNavState {
    private var selectedIndex = 0
    
    fun select(index: Int) {
        selectedIndex = index
    }
    
    fun getSelectedIndex(): Int {
        return selectedIndex
    }
    
    fun isSelected(index: Int): Boolean {
        return selectedIndex == index
    }
}
```

### BottomNavBadgeManager

```kotlin
class BottomNavBadgeManager {
    private val badges = mutableMapOf<Int, Int>()
    
    fun setBadge(index: Int, count: Int) {
        badges[index] = count
    }
    
    fun getBadge(index: Int): Int {
        return badges[index] ?: 0
    }
    
    fun clearBadge(index: Int) {
        badges.remove(index)
    }
}
```

### BottomNavNotifier

```kotlin
class BottomNavNotifier {
    
    fun notifyChanged(index: Int) {
        // Notificar cambio de navegación
    }
    
    fun notifyBadgeChanged(index: Int, count: Int) {
        // Notificar cambio de badge
    }
}
```

## Integración con UI

```kotlin
@Composable
fun BottomNavScreen(
    viewModel: BottomNavViewModel = koinViewModel()
) {
    val items by viewModel.items.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppBottomNavigation.Render(items, config)
}
```

## Manejo de errores

```kotlin
sealed class BottomNavException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : BottomNavException(message)
    class EmptyItems(message: String) : BottomNavException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Selección:** < 16ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de índice** — índice válido
2. **Validación de ítems** — ítems no vacíos
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppBottomNavigation`
2. Implementar `BottomNavRenderer`
3. Implementar `BottomNavState`
4. Implementar `BottomNavBadgeManager`
5. Implementar `BottomNavNotifier`
6. Tests unitarios
