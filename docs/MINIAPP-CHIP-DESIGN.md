# Design: MiniAppChip

## Overview

The MiniAppChip manages the chips for mini-apps. It provides chips seleccionables with icons and actions.

## Responsibilities

1. **Render** chips defined in YAML
2. **Manage** chips selection
3. **Show** icons in chips
4. **Notify** selection changes

## Architecture

```
MiniAppChip
├── ChipRenderer (chip renderer)
├── ChipState (state chip)
├── ChipSelectionManager (selection manager)
└── ChipNotifier (chip notifier)
```

## Flow chip

```
1. MiniAppChip.render(options, config)
   └── ChipRenderer.render(options, config)
       └── Show chips
       └── Apply selection
       └── Return ChipView
   
2. MiniAppChip.select(option)
   └── ChipSelectionManager.select(option)
       └── Set selection
       └── Notify change
```

## Components

### MiniAppChip

```kotlin
class MiniAppChip(
    private val renderer: ChipRenderer,
    private val state: ChipState,
    private val selectionManager: ChipSelectionManager,
    private val notifier: ChipNotifier
) {
    /**
     * Renders a chips grupo.
     */
    @Composable
    fun Render(options: List<String>, config: ChipConfig? = null) {
        renderer.Render(options, config)
    }
    
    /**
     * Selects a chip.
     */
    fun select(option: String) {
        selectionManager.select(option)
        notifier.notifyChanged(option)
    }
    
    /**
     * Returns the option selected.
     */
    fun getSelected(): String? {
        return state.getSelected()
    }
    
    /**
     * Checks if a chip is selected.
     */
    fun isSelected(option: String): Boolean {
        return state.isSelected(option)
    }
    
    /**
     * Clears the selection.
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
                    onClick = { /* Select */ },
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
        // Deseleccionar option
    }
}
```

### ChipNotifier

```kotlin
class ChipNotifier {
    
    fun notifyChanged(selected: String?) {
        // Notify selection change
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class ChipException(message: String) : Exception(message) {
    class InvalidSelection(message: String) : ChipException(message)
    class DuplicateOption(message: String) : ChipException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Selection:** < 1ms
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient rendering** - render only changes
3. **efficient notification** - notification optimized

## Security

1. **selection validation** - selection valid
2. **options validation** - options valid
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppChip`
2. Implement `ChipRenderer`
3. Implement `ChipState`
4. Implement `ChipSelectionManager`
5. Implement `ChipNotifier`
6. Tests unitarios
