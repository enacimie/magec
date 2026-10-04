# Diseño: MiniAppChip

## Visión general

El MiniAppChip es el componente que gestiona los chips de las mini-apps. Proporciona chips seleccionables con iconos y acciones.

## Responsabilidades

1. **Renderizar** chips definidos en YAML
2. **Gestionar** selección de chips
3. **Mostrar** iconos en chips
4. **Notificar** cambios de selección

## Arquitectura

```
MiniAppChip
├── ChipRenderer (renderizador de chips)
├── ChipState (estado de chip)
├── ChipSelectionManager (gestor de selección)
└── ChipNotifier (notificador de chips)
```

## Flujo de chip

```
1. MiniAppChip.render(options, config)
   └── ChipRenderer.render(options, config)
       └── Mostrar chips
       └── Aplicar selección
       └── Retornar ChipView
   
2. MiniAppChip.select(option)
   └── ChipSelectionManager.select(option)
       └── Establecer selección
       └── Notificar cambio
```

## Componentes

### MiniAppChip

```kotlin
class MiniAppChip(
    private val renderer: ChipRenderer,
    private val state: ChipState,
    private val selectionManager: ChipSelectionManager,
    private val notifier: ChipNotifier
) {
    /**
     * Renderiza un grupo de chips.
     */
    @Composable
    fun Render(options: List<String>, config: ChipConfig? = null) {
        renderer.Render(options, config)
    }
    
    /**
     * Selecciona un chip.
     */
    fun select(option: String) {
        selectionManager.select(option)
        notifier.notifyChanged(option)
    }
    
    /**
     * Obtiene la opción seleccionada.
     */
    fun getSelected(): String? {
        return state.getSelected()
    }
    
    /**
     * Verifica si un chip está seleccionado.
     */
    fun isSelected(option: String): Boolean {
        return state.isSelected(option)
    }
    
    /**
     * Limpia la selección.
     */
    fun clear() {
        state.clear()
        notifier.notifyChanged(null)
    }
}

data class ChipConfig(
    val multiple: Boolean = false,
    val showIcon: Boolean = true
)
```

### ChipRenderer

```kotlin
class ChipRenderer {
    
    @Composable
    fun Render(options: List<String>, config: ChipConfig?) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(options) { option ->
                FilterChip(
                    selected = false,
                    onClick = { /* Seleccionar */ },
                    label = { Text(option) },
                    leadingIcon = if (config?.showIcon == true) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null
                )
            }
        }
    }
}
```

### ChipState

```kotlin
class ChipState {
    private var selected: String? = null
    private val selectedSet = mutableSetOf<String>()
    
    fun select(option: String) {
        selected = option
        selectedSet.add(option)
    }
    
    fun getSelected(): String? {
        return selected
    }
    
    fun isSelected(option: String): Boolean {
        return selectedSet.contains(option)
    }
    
    fun clear() {
        selected = null
        selectedSet.clear()
    }
}
```

### ChipSelectionManager

```kotlin
class ChipSelectionManager(
    private val state: ChipState
) {
    fun select(option: String) {
        state.select(option)
    }
    
    fun deselect(option: String) {
        // Deseleccionar opción
    }
}
```

### ChipNotifier

```kotlin
class ChipNotifier {
    
    fun notifyChanged(selected: String?) {
        // Notificar cambio de selección
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ChipScreen(
    viewModel: ChipViewModel = koinViewModel()
) {
    val options by viewModel.options.collectAsState()
    val selected by viewModel.selected.collectAsState()
    
    LazyRow {
        items(options) { option ->
            FilterChip(
                selected = option == selected,
                onClick = { viewModel.select(option) },
                label = { Text(option) }
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ChipException(message: String) : Exception(message) {
    class InvalidSelection(message: String) : ChipException(message)
    class DuplicateOption(message: String) : ChipException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Selección:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de selección** — selección válida
2. **Validación de opciones** — opciones válidas
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppChip`
2. Implementar `ChipRenderer`
3. Implementar `ChipState`
4. Implementar `ChipSelectionManager`
5. Implementar `ChipNotifier`
6. Tests unitarios
