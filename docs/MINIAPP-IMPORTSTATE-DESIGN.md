# Design: MiniAppImportState

## Overview

The MiniAppImportState manages the import states for mini-apps. It provides import dialogs with options and actions.

## Responsibilities
1. **Render** import states defined in YAML
2. **Show** import options
3. **Manage** import action
4. **Notify** import changes

## Architecture

```
MiniAppImportState
├── ImportStateRenderer (state renderer)
├── ImportState (import state)
├── ImportActionManager (manager actions)
└── ImportStateNotifier (state notifier)
```

## Flow import state

```
1. MiniAppImportState.render(config)
   └── ImportStateRenderer.render(config)
       └── Show import options
       └── Show action
       └── Return ImportStateView
   
2. MiniAppImportState.import(data)
   └── ImportActionManager.import(data)
       └── Import content
       └── Return Boolean
```

## Components

### MiniAppImportState

```kotlin
class MiniAppImportState(
    private val renderer: ImportStateRenderer,
    private val state: ImportState,
    private val actionManager: ImportActionManager,
    private val notifier: ImportStateNotifier
) {
    /**
     * Renders an import state.
     */
    @Composable
    fun Render(config: ImportStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Imports content.
     */
    suspend fun import(data: ImportData): Boolean {
        return actionManager.import(data)
    }
    
    /**
     * Returns the content importado.
     */
    fun getImportContent(): ImportData? {
        return state.getImportContent()
    }
    
    /**
     * Sets the content importado.
     */
    fun setImportContent(data: ImportData) {
        state.setImportContent(data)
        notifier.notifyChanged(data)
    }
}

data class ImportStateConfig(
    val showPreview: Boolean = true
)

data class ImportData(
    val source: ImportSource,
    val content: String
)

enum class ImportSource {
    FILE,
    URL,
    CLIPBOARD
}
```

### ImportStateRenderer

```kotlin
class ImportStateRenderer {
    
    @Composable
    fun Render(config: ImportStateConfig?) {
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
                text = "Import",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // font Options
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Select the source:",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // font Buttons
            Column {
                ImportSource.values().forEach { source ->
                    OutlinedButton(
                        onClick = { /* Select font */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when (source) {
                                ImportSource.FILE -> "From file"
                                ImportSource.URL -> "From URL"
                                ImportSource.CLIPBOARD -> "From clipboard"
                            }
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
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
                            text = "Content to import...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // import Action
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Import */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Import")
            }
        }
    }
}
```

### ImportState

```kotlin
class ImportState {
    private var importContent: ImportData? = null
    
    fun setImportContent(data: ImportData) {
        importContent = data
    }
    
    fun getImportContent(): ImportData? {
        return importContent
    }
}
```

### ImportActionManager

```kotlin
class ImportActionManager(
    private val context: Context
) {
    suspend fun import(data: ImportData): Boolean {
        // Import content
        return true
    }
}
```

### ImportStateNotifier

```kotlin
class ImportStateNotifier {
    
    fun notifyChanged(data: ImportData) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun ImportStateScreen(
    viewModel: ImportStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppImportState.Render(config)
}
```

## Error handling

```kotlin
sealed class ImportStateException(message: String) : Exception(message) {
    class ImportFailed(message: String) : ImportStateException(message)
    class InvalidSource(message: String) : ImportStateException(message)
}
```

## Performance
- **Rendered:** < 50ms
- **Import:** content Depends
- **Notification:** < 1ms

### Optimizations
1. **state cache** - state in memory
2. **efficient import** - import optimized
3. **efficient notification** - notification optimized

## Security
1. **font validation** - font valid
2. **safe notification** - notification without sensitive data

## Next steps
1. Implement `MiniAppImportState`
2. Implement `ImportStateRenderer`
3. Implement `ImportState`
4. Implement `ImportActionManager`
5. Implement `ImportStateNotifier`
6. Tests unitarios
