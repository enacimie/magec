# Design: MiniAppPrintState

## Overview

The MiniAppPrintState manages the print states for mini-apps. It provides print dialogs with options and actions.

## Responsibilities

1. **Render** print states defined in YAML
2. **Show** print options
3. **Manage** print action
4. **Notify** print changes

## Architecture

```
MiniAppPrintState
├── PrintStateRenderer (state renderer)
├── PrintState (print state)
├── PrintActionManager (manager actions)
└── PrintStateNotifier (state notifier)
```

## Flow print state

```
1. MiniAppPrintState.render(config)
   └── PrintStateRenderer.render(config)
       └── Show print options
       └── Show action
       └── Return PrintStateView
   
2. MiniAppPrintState.print(data)
   └── PrintActionManager.print(data)
       └── Print content
       └── Return Boolean
```

## Components

### MiniAppPrintState

```kotlin
class MiniAppPrintState(
    private val renderer: PrintStateRenderer,
    private val state: PrintState,
    private val actionManager: PrintActionManager,
    private val notifier: PrintStateNotifier
) {
    /**
     * Renders a print state.
     */
    @Composable
    fun Render(config: PrintStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Prints content.
     */
    suspend fun print(data: PrintData): Boolean {
        return actionManager.print(data)
    }
    
    /**
     * Returns the content to print.
     */
    fun getPrintContent(): PrintData? {
        return state.getPrintContent()
    }
    
    /**
     * Sets the content to print.
     */
    fun setPrintContent(data: PrintData) {
        state.setPrintContent(data)
        notifier.notifyChanged(data)
    }
}

data class PrintStateConfig(
    val showPreview: Boolean = true
)

data class PrintData(
    val title: String,
    val content: String
}
```

### PrintStateRenderer

```kotlin
class PrintStateRenderer {
    
    @Composable
    fun Render(config: PrintStateConfig?) {
        val showPreview = config?.showPreview ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Title
            Text(
                text = "Print",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // preview
            if (showPreview) {
                Spacer(modifier = Modifier.height(16.dp))
                
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.titleSmall
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Content to print...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // print Action
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Print */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Print")
            }
        }
    }
}
```

### PrintState

```kotlin
class PrintState {
    private var printContent: PrintData? = null
    
    fun setPrintContent(data: PrintData) {
        printContent = data
    }
    
    fun getPrintContent(): PrintData? {
        return printContent
    }
}
```

### PrintActionManager

```kotlin
class PrintActionManager(
    private val context: Context
) {
    suspend fun print(data: PrintData): Boolean {
        // Print content
        return true
    }
}
```

### PrintStateNotifier

```kotlin
class PrintStateNotifier {
    
    fun notifyChanged(data: PrintData) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun PrintStateScreen(
    viewModel: PrintStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppPrintState.Render(config)
}
```

## Error handling

```kotlin
sealed class PrintStateException(message: String) : Exception(message) {
    class PrintFailed(message: String) : PrintStateException(message)
    class InvalidData(message: String) : PrintStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Print:** content Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient print** - print optimized
3. **efficient notification** - notification optimized

## Security

1. **Validation data** - data valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppPrintState`
2. Implement `PrintStateRenderer`
3. Implement `PrintState`
4. Implement `PrintActionManager`
5. Implement `PrintStateNotifier`
6. Tests unitarios
