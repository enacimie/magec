# Design: MiniAppFeedbackState

## Overview

The MiniAppFeedbackState manages the feedback states for mini-apps. It provides feedback forms with rating and comments.

## Responsibilities

1. **Render** feedback states defined in YAML
2. **Show** feedback form
3. **Manage** feedback send
4. **Notify** feedback changes

## Architecture

```
MiniAppFeedbackState
├── FeedbackStateRenderer (state renderer)
├── FeedbackState (feedback state)
├── FeedbackManager (feedback manager)
└── FeedbackStateNotifier (state notifier)
```

## Flow feedback state

```
1. MiniAppFeedbackState.render(config)
   └── FeedbackStateRenderer.render(config)
       └── Show form
       └── Configure fields
       └── Return FeedbackStateView
   
2. MiniAppFeedbackState.submit(feedback)
   └── FeedbackManager.submit(feedback)
       └── Send feedback
       └── Return Boolean
```

## Components

### MiniAppFeedbackState

```kotlin
class MiniAppFeedbackState(
    private val renderer: FeedbackStateRenderer,
    private val state: FeedbackState,
    private val manager: FeedbackManager,
    private val notifier: FeedbackStateNotifier
) {
    /**
     * Renders a feedback state.
     */
    @Composable
    fun Render(config: FeedbackStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Sends the feedback.
     */
    suspend fun submit(feedback: FeedbackData): Boolean {
        return manager.submit(feedback)
    }
    
    /**
     * Returns the rating current.
     */
    fun getRating(): Int {
        return state.getRating()
    }
    
    /**
     * Sets the rating.
     */
    fun setRating(rating: Int) {
        state.setRating(rating)
        notifier.notifyChanged(rating)
    }
    
    /**
     * Returns the comment current.
     */
    fun getComment(): String {
        return state.getComment()
    }
    
    /**
     * Sets the comment.
     */
    fun setComment(comment: String) {
        state.setComment(comment)
        notifier.notifyChanged(comment)
    }
}

data class FeedbackStateConfig(
    val showRating: Boolean = true,
    val showComment: Boolean = true
)

data class FeedbackData(
    val rating: Int,
    val comment: String
)
```

### FeedbackStateRenderer

```kotlin
class FeedbackStateRenderer {
    
    @Composable
    fun Render(config: FeedbackStateConfig?) {
        val showRating = config?.showRating ?: true
        val showComment = config?.showComment ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Title
            Text(
                text = "Your opinion matters",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Rating
            if (showRating) {
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "How would you rate your experience?",
                    style = MaterialTheme.typography.bodyMedium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row {
                    repeat(5) { index ->
                        IconButton(
                            onClick = { /* Set rating */ }
                        ) {
                            Icon(
                                imageVector = if (index < 3) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Star ${index + 1}"
                            )
                        }
                    }
                }
            }
            
            // Comment
            if (showComment) {
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = "",
                    onValueChange = { },
                    label = { Text("Comments") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
            }
            
            // send Button
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Send feedback */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Send feedback")
            }
        }
    }
}
```

### FeedbackState

```kotlin
class FeedbackState {
    private var rating = 0
    private var comment = ""
    
    fun setRating(rating: Int) {
        this.rating = rating
    }
    
    fun getRating(): Int {
        return rating
    }
    
    fun setComment(comment: String) {
        this.comment = comment
    }
    
    fun getComment(): String {
        return comment
    }
}
```

### FeedbackManager

```kotlin
class FeedbackManager(
    private val httpClient: HttpClient
) {
    suspend fun submit(feedback: FeedbackData): Boolean {
        // Send feedback
        return true
    }
}
```

### FeedbackStateNotifier

```kotlin
class FeedbackStateNotifier {
    
    fun notifyChanged(value: Any) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun FeedbackStateScreen(
    viewModel: FeedbackStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppFeedbackState.Render(config)
}
```

## Error handling

```kotlin
sealed class FeedbackStateException(message: String) : Exception(message) {
    class InvalidRating(message: String) : FeedbackStateException(message)
    class SubmitFailed(message: String) : FeedbackStateException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Send:** < 2s
- **Notification:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **efficient send** - send optimized
3. **efficient notification** - notification optimized

## Security

1. **rating validation** - rating between 1 and 5
2. **comment validation** - comment < 1000 characters
3. **safe notification** - notification without sensitive data

## Next steps

1. Implement `MiniAppFeedbackState`
2. Implement `FeedbackStateRenderer`
3. Implement `FeedbackState`
4. Implement `FeedbackManager`
5. Implement `FeedbackStateNotifier`
6. Tests unitarios
