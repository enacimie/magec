# Diseño: MiniAppTabs

## Visión general

El MiniAppTabs es el componente que gestiona las pestañas de las mini-apps. Proporciona pestañas con iconos, indicadores y gestos.

## Responsabilidades

1. **Renderizar** pestañas definidas en YAML
2. **Gestionar** selección de pestañas
3. **Mostrar** indicadores de pestaña
4. **Notificar** cambios de pestaña

## Arquitectura

```
MiniAppTabs
├── TabsRenderer (renderizador de pestañas)
├── TabsState (estado de pestañas)
├── TabIndicatorManager (gestor de indicadores)
└── TabsNotifier (notificador de pestañas)
```

## Flujo de pestañas

```
1. MiniAppTabs.render(tabs, config)
   └── TabsRenderer.render(tabs, config)
       └── Mostrar pestañas
       └── Configurar indicadores
       └── Retornar TabsView
   
2. MiniAppTabs.select(index)
   └── TabsState.select(index)
       └── Establecer selección
       └── Notificar cambio
```

## Componentes

### MiniAppTabs

```kotlin
class MiniAppTabs(
    private val renderer: TabsRenderer,
    private val state: TabsState,
    private val indicatorManager: TabIndicatorManager,
    private val notifier: TabsNotifier
) {
    /**
     * Renderiza un grupo de pestañas.
     */
    @Composable
    fun Render(tabs: List<TabItem>, config: TabsConfig? = null) {
        renderer.Render(tabs, config)
    }
    
    /**
     * Selecciona una pestaña.
     */
    fun select(index: Int) {
        state.select(index)
        indicatorManager.update(index)
        notifier.notifyChanged(index)
    }
    
    /**
     * Obtiene la pestaña seleccionada.
     */
    fun getSelectedIndex(): Int {
        return state.getSelectedIndex()
    }
    
    /**
     * Verifica si una pestaña está seleccionada.
     */
    fun isSelected(index: Int): Boolean {
        return state.isSelected(index)
    }
}

data class TabItem(
    val title: String,
    val icon: String? = null,
    val badge: Int? = null
)

data class TabsConfig(
    val scrollable: Boolean = false,
    val showIndicator: Boolean = true,
    val indicatorColor: Color? = null
)
```

### TabsRenderer

```kotlin
class TabsRenderer {
    
    @Composable
    fun Render(tabs: List<TabItem>, config: TabsConfig?) {
        val selectedIndex = remember { mutableStateOf(0) }
        
        Column {
            // Tab Row
            if (config?.scrollable == true) {
                ScrollableTabRow(
                    selectedTabIndex = selectedIndex.value,
                    edgePadding = 0.dp
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = selectedIndex.value == index,
                            onClick = { selectedIndex.value = index },
                            text = { Text(tab.title) },
                            icon = tab.icon?.let { iconName ->
                                {
                                    Icon(
                                        imageVector = getIcon(iconName),
                                        contentDescription = null
                                    )
                                }
                            }
                        )
                    }
                }
            } else {
                TabRow(
                    selectedTabIndex = selectedIndex.value
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = selectedIndex.value == index,
                            onClick = { selectedIndex.value = index },
                            text = { Text(tab.title) },
                            icon = tab.icon?.let { iconName ->
                                {
                                    Icon(
                                        imageVector = getIcon(iconName),
                                        contentDescription = null
                                    )
                                }
                            }
                        )
                    }
                }
            }
            
            // Contenido de la pestaña
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Text(
                    text = "Contenido de la pestaña ${selectedIndex.value + 1}",
                    modifier = Modifier.align(Alignment.Center)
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

### TabsState

```kotlin
class TabsState {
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

### TabIndicatorManager

```kotlin
class TabIndicatorManager {
    
    fun update(index: Int) {
        // Actualizar indicador de pestaña
    }
}
```

### TabsNotifier

```kotlin
class TabsNotifier {
    
    fun notifyChanged(index: Int) {
        // Notificar cambio de pestaña
    }
}
```

## Integración con UI

```kotlin
@Composable
fun TabsScreen(
    viewModel: TabsViewModel = koinViewModel()
) {
    val tabs by viewModel.tabs.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppTabs.Render(tabs, config)
}
```

## Manejo de errores

```kotlin
sealed class TabsException(message: String) : Exception(message) {
    class InvalidIndex(message: String) : TabsException(message)
    class EmptyTabs(message: String) : TabsException(message)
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
2. **Validación de pestañas** — pestañas no vacías
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppTabs`
2. Implementar `TabsRenderer`
3. Implementar `TabsState`
4. Implementar `TabIndicatorManager`
5. Implementar `TabsNotifier`
6. Tests unitarios
