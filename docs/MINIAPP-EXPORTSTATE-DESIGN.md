# Design: MiniAppExportState

## Overview

The MiniAppExportState manages the export states for mini-apps. It provides export dialogs with options and actions.

## Responsibilities
1. **Render** export states defined in YAML
2. **Show** export options
3. **Manage** export action
4. **Notify** export changes

## Architecture

```
MiniAppExportState
├── ExportStateRenderer (state renderer)
├── ExportState (export state)
├── ExportActionManager (manager actions)
└── ExportStateNotifier (state notifier)
```

## Flow export state

```
1. MiniAppExportState.render(config)
   └── ExportStateRenderer.render(config)
       └── Show export options
       └── Show action
       └── Return ExportStateView
   
2. MiniAppExportState.export(data)
   └── ExportActionManager.export(data)
       └── Export content
       └── Return Boolean
```

## Components

### MiniAppExportState

```kotlin
class MiniAppExportState(
    private val renderer: ExportStateRenderer,
    private val state: ExportState,
    private val actionManager: ExportActionManager,
    private val notifier: ExportStateNotifier
) {
    /**
     * Renders an export state.
     */
    @Composable
    fun Render(config: ExportStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Exports content.
     */
    suspend fun export(data: ExportData): Boolean {
        return actionManager.export(data)
    }
    
    /**
     * Returns the content to export.
     */
    fun getExportContent(): ExportData? {
        return state.getExportContent()
    }
    
    /**
     * Sets the content to export.
     */
    fun setExportContent(data: ExportData) {
        state.setExportContent(data)
        notifier.notifyChanged(data)
    }
}

data class ExportStateConfig(
    val showPreview: Boolean = true
)

data class ExportData(
    val format: ExportFormat,
    val content: String
)

enum class ExportFormat {
    PDF,
    CSV,
    JSON,
    XML
}
```

### ExportStateRenderer

```kotlin
class ExportStateRenderer {
    
    @Composable
    fun Render(config: ExportStateConfig?) {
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
                text = "Export",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // format Options
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Select the format:",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // format Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExportFormat.values().forEach { format ->
                    FilterChip(
                        selected = false,
                        onClick = { /* Select format */ },
                        label = { Text(format.name) }
                    )
                }
            }
            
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
                            text = "Content to export...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // export Action
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Export */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Export")
            }
        }
    }
}
```

### ExportState

```kotlin
class ExportState {
    private var exportContent: ExportData? = null
    
    fun setExportContent(data: ExportData) {
        exportContent = data
    }
    
    fun getExportContent(): ExportData? {
        return exportContent
    }
}
```

### ExportActionManager

```kotlin
class ExportActionManager(
    private val context: Context
) {
    suspend fun export(data: ExportData): Boolean {
        // Export content
        return true
    }
}
```

### ExportStateNotifier

```kotlin
class ExportStateNotifier {
    
    fun notifyChanged(data: ExportData) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun ExportStateScreen(
    viewModel: ExportStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppExportState.Render(config)
}
```

## Error handling

```kotlin
sealed class ExportStateException(message: String) : Exception(message) {
    class ExportFailed(message: String) : ExportStateException(message)
    class InvalidFormat(message: String) : ExportStateException(message)
}
```

## Performance

### Objetivos
- **Rendered:** < 50ms
- **Export:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient export** - export optimized
3. **efficient notification** - notification optimized

## Security
1. **format validation** - format valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppExportState`
2. Implement `ExportStateRenderer`
3. Implement `ExportState`
4. Implement `ExportActionManager`
5. Implement `ExportStateNotifier`
6. Tests unitarios
