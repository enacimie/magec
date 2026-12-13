# Design: MiniAppRatingState

## Overview

The MiniAppRatingState manages the rating states for mini-apps. It provides rating forms with stars and comments.

## Responsibilities

1. **Render** rating states defined in YAML
2. **Show** rating form
3. **Manage** rating send
4. **Notify** rating changes

## Architecture

```
MiniAppRatingState
├── RatingStateRenderer (state renderer)
├── RatingState (rating state)
├── RatingManager (rating manager)
└── RatingStateNotifier (state notifier)
```

## Flow rating state

```
1. MiniAppRatingState.render(config)
   └── RatingStateRenderer.render(config)
       └── Show form
       └── Configure fields
       └── Return RatingStateView
   
2. MiniAppRatingState.submit(rating)
   └── RatingManager.submit(rating)
       └── Send rating
       └── Return Boolean
```

## Components

### MiniAppRatingState

```kotlin
class MiniAppRatingState(
    private val renderer: RatingStateRenderer,
    private val state: RatingState,
    private val manager: RatingManager,
    private val notifier: RatingStateNotifier
) {
    /**
     * Renders a rating state.
     */
    @Composable
    fun Render(config: RatingStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Sends the rating.
     */
    suspend fun submit(rating: RatingData): Boolean {
        return manager.submit(rating)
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

data class RatingStateConfig(
    val showComment: Boolean = true
)

data class RatingData(
    val rating: Int,
    val comment: String
)
```

### RatingStateRenderer

```kotlin
class RatingStateRenderer {
    
    @Composable
    fun Render(config: RatingStateConfig?) {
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
                text = "Rate your experience",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Stars
            Spacer(modifier = Modifier.height(16.dp))
            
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
                onClick = { /* Send rating */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Submit rating")
            }
        }
    }
}
```

### RatingState

```kotlin
class RatingState {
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

### RatingManager

```kotlin
class RatingManager(
    private val httpClient: HttpClient
) {
    suspend fun submit(rating: RatingData): Boolean {
        // Send rating
        return true
    }
}
```

### RatingStateNotifier

```kotlin
class RatingStateNotifier {
    
    fun notifyChanged(value: Any) {
        // Notify change
    }
}
```

## UI integration

```kotlin
@Composable
fun RatingStateScreen(
    viewModel: RatingStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppRatingState.Render(config)
}
```

## Error handling

```kotlin
sealed class RatingStateException(message: String) : Exception(message) {
    class InvalidRating(message: String) : RatingStateException(message)
    class SubmitFailed(message: String) : RatingStateException(message)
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

1. Implement `MiniAppRatingState`
2. Implement `RatingStateRenderer`
3. Implement `RatingState`
4. Implement `RatingManager`
5. Implement `RatingStateNotifier`
6. Tests unitarios
