# Design: MiniAppShareState

## Overview

The MiniAppShareState manages the sharing states for mini-apps. It provides sharing dialogs with options and actions.

## Responsibilities

1. **Render** sharing states defined in YAML
2. **Show** sharing options
3. **Manage** sharing action
4. **Notify** sharing changes

## Architecture

```
MiniAppShareState
├── ShareStateRenderer (state renderer)
├── ShareState (sharing state)
├── ShareActionManager (manager actions)
└── ShareStateNotifier (state notifier)
```

## Flow sharing state

```
1. MiniAppShareState.render(config)
   └── ShareStateRenderer.render(config)
       └── Show sharing options
       └── Show action
       └── Return ShareStateView
   
2. MiniAppShareState.share(data)
   └── ShareActionManager.share(data)
       └── Sharing content
       └── Return Boolean
```

## Components

### MiniAppShareState

```kotlin
class MiniAppShareState(
    private val renderer: ShareStateRenderer,
    private val state: ShareState,
    private val actionManager: ShareActionManager,
    private val notifier: ShareStateNotifier
) {
    /**
     * Renders a sharing state.
     */
    @Composable
    fun Render(config: ShareStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Shares content.
     */
    suspend fun share(data: ShareData): Boolean {
        return actionManager.share(data)
    }
    
    /**
     * Returns the content to sharing.
     */
    fun getShareContent(): ShareData? {
        return state.getShareContent()
    }
    
    /**
     * Sets the content to sharing.
     */
    fun setShareContent(data: ShareData) {
        state.setShareContent(data)
        notifier.notifyChanged(data)
    }
}

data class ShareStateConfig(
    val showCopyLink: Boolean = true
)

data class ShareData(
    val title: String,
    val text: String,
    val url: String? = null
)
```

### ShareStateRenderer

```kotlin
class ShareStateRenderer {
    
    @Composable
    fun Render(config: ShareStateConfig?) {
        val showCopyLink = config?.showCopyLink ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Title
            Text(
                text = "Share",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // sharing Options
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Sharing in redes sociales
                IconButton(
                    onClick = { /* Sharing in Facebook */ }
                ) {
                    Icon(Icons.Default.Facebook, "Facebook")
                }
                
                IconButton(
                    onClick = { /* Sharing in Twitter */ }
                ) {
                    Icon(Icons.Default.Share, "Twitter")
                }
                
                IconButton(
                    onClick = { /* Sharing in WhatsApp */ }
                ) {
                    Icon(Icons.Default.Chat, "WhatsApp")
                }
            }
            
            // Copy enlace
            if (showCopyLink) {
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedButton(
                    onClick = { /* Copy enlace */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copy link")
                }
            }
        }
    }
}
```

### ShareState

```kotlin
class ShareState {
    private var shareContent: ShareData? = null
    
    fun setShareContent(data: ShareData) {
        shareContent = data
    }
    
    fun getShareContent(): ShareData? {
        return shareContent
    }
}
```

### ShareActionManager

```kotlin
class ShareActionManager(
    private val context: Context
) {
    suspend fun share(data: ShareData): Boolean {
        // Sharing content
        return true
    }
}
```

### ShareStateNotifier

```kotlin
class ShareStateNotifier {
    
    fun notifyChanged(data: ShareData) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun ShareStateScreen(
    viewModel: ShareStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppShareState.Render(config)
}
```

## Error handling

```kotlin
sealed class ShareStateException(message: String) : Exception(message) {
    class ShareFailed(message: String) : ShareStateException(message)
    class InvalidData(message: String) : ShareStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Sharing:** content Depends
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient sharing** - sharing optimized
3. **efficient notification** - notification optimized

## Security

1. **Validation data** - data valid
2. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppShareState`
2. Implement `ShareStateRenderer`
3. Implement `ShareState`
4. Implement `ShareActionManager`
5. Implement `ShareStateNotifier`
6. Tests unitarios
