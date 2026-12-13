# Design: MiniAppBottomSheet

## Overview

The MiniAppBottomSheet manages the bottom sheets for mini-apps. It provides panels sliding from the bottom part with content customizable.

## Responsibilities

1. **Render** bottom sheets defined in YAML
2. **Manage** bottom state sheet
3. **Handle** bottom actions sheet
4. **Animate** apertura and close

## Architecture

```
MiniAppBottomSheet
├── BottomSheetRenderer (bottom renderer sheets)
├── BottomSheetState (bottom state sheet)
├── BottomSheetActionManager (manager actions)
└── BottomSheetAnimationManager (animation manager)
```

## bottom Flow sheet

```
1. MiniAppBottomSheet.show(sheet)
   └── BottomSheetRenderer.show(sheet)
       └── Show bottom sheet
       └── Animate apertura
       └── Return BottomSheetView
   
2. MiniAppBottomSheet.dismiss()
   └── BottomSheetState.dismiss()
       └── Animate close
       └── Ocultar bottom sheet
   
3. MiniAppBottomSheet.executeAction(action)
   └── BottomSheetActionManager.execute(action)
       └── Run action
       └── Close bottom sheet
```

## Components

### MiniAppBottomSheet

```kotlin
class MiniAppBottomSheet(
    private val renderer: BottomSheetRenderer,
    private val state: BottomSheetState,
    private val actionManager: BottomSheetActionManager,
    private val animationManager: BottomSheetAnimationManager
) {
    /**
     * Reveals a bottom sheet.
     */
    @Composable
    fun Show(sheet: MiniAppBottomSheetData) {
        renderer.Show(sheet)
    }
    
    /**
     * Discards the bottom sheet.
     */
    fun dismiss() {
        state.dismiss()
    }
    
    /**
     * Runs a bottom action sheet.
     */
    fun executeAction(action: BottomSheetAction) {
        actionManager.execute(action)
        dismiss()
    }
    
    /**
     * Checks if there is a bottom sheet visible.
     */
    fun isVisible(): Boolean {
        return state.isVisible()
    }
}
```

### BottomSheetRenderer

```kotlin
class BottomSheetRenderer {
    
    @Composable
    fun Show(sheet: MiniAppBottomSheetData) {
        val sheetState = rememberModalBottomSheetState()
        
        ModalBottomSheet(
            onDismissRequest = { },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                // Title
                sheet.title?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleMedium
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                }
                
                // Content
                Text(
                    text = sheet.content,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Actions
                sheet.actions.forEach { action ->
                    Button(
                        onClick = { /* Run action */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(action.label)
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

data class MiniAppBottomSheetData(
    val title: String? = null,
    val content: String,
    val actions: List<BottomSheetAction> = emptyList()
)

data class BottomSheetAction(
    val label: String,
    val type: BottomSheetActionType,
    val value: String? = null
)

enum class BottomSheetActionType {
    CONFIRM,
    CANCEL,
    CUSTOM
}
```

### BottomSheetState

```kotlin
class BottomSheetState {
    private var sheet: MiniAppBottomSheetData? = null
    private var isVisible = false
    
    fun show(sheet: MiniAppBottomSheetData) {
        this.sheet = sheet
        isVisible = true
    }
    
    fun dismiss() {
        sheet = null
        isVisible = false
    }
    
    fun isVisible(): Boolean {
        return isVisible
    }
    
    fun getSheet(): MiniAppBottomSheetData? {
        return sheet
    }
}
```

### BottomSheetActionManager

```kotlin
class BottomSheetActionManager {
    private var onConfirm: (() -> Unit)? = null
    private var onCancel: (() -> Unit)? = null
    private var onCustom: ((String?) -> Unit)? = null
    
    fun setOnConfirm(action: () -> Unit) {
        onConfirm = action
    }
    
    fun setOnCancel(action: () -> Unit) {
        onCancel = action
    }
    
    fun setOnCustom(action: (String?) -> Unit) {
        onCustom = action
    }
    
    fun execute(action: BottomSheetAction) {
        when (action.type) {
            BottomSheetActionType.CONFIRM -> onConfirm?.invoke()
            BottomSheetActionType.CANCEL -> onCancel?.invoke()
            BottomSheetActionType.CUSTOM -> onCustom?.invoke(action.value)
        }
    }
}
```

### BottomSheetAnimationManager

```kotlin
class BottomSheetAnimationManager {
    
    fun getEnterAnimation(): EnterTransition {
        return slideInVertically(initialOffsetY = { it })
    }
    
    fun getExitAnimation(): ExitTransition {
        return slideOutVertically(targetOffsetY = { it })
    }
}
```

## UI integration

```kotlin
@Composable
fun BottomSheetScreen(
    viewModel: BottomSheetViewModel = koinViewModel()
) {
    val sheet by viewModel.sheet.collectAsState()
    val isVisible by viewModel.isVisible.collectAsState()
    
    if (isVisible && sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismiss() }
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                sheet!!.title?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                
                Text(
                    text = sheet!!.content,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                sheet!!.actions.forEach { action ->
                    Button(
                        onClick = { viewModel.executeAction(action) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(action.label)
                    }
                }
            }
        }
    }
}
```

## Error handling

```kotlin
sealed class BottomSheetException(message: String) : Exception(message) {
    class InvalidSheet(message: String) : BottomSheetException(message)
    class ActionFailed(message: String) : BottomSheetException(message)
    class AnimationFailed(message: String) : BottomSheetException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Animation:** < 300ms
- **Action:** < 10ms

### Optimizations

1. **state cache** - state in memory
2. **conditional rendering** - only render if is visible
3. **efficient animation** - animation optimized

## Security

1. **sheet validation** - sheet valid
2. **Validation action** - action valid
3. **HTML escape** - avoid XSS in content

## Next steps

1. Implement `MiniAppBottomSheet`
2. Implement `BottomSheetRenderer`
3. Implement `BottomSheetState`
4. Implement `BottomSheetActionManager`
5. Implement `BottomSheetAnimationManager`
6. Tests unitarios
