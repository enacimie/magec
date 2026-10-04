# Diseño: MiniAppFeedbackState

## Visión general

El MiniAppFeedbackState es el componente que gestiona los estados de feedback de las mini-apps. Proporciona formularios de feedback con calificación y comentarios.

## Responsabilidades

1. **Renderizar** estados de feedback definidos en YAML
2. **Mostrar** formulario de feedback
3. **Gestionar** envío de feedback
4. **Notificar** cambios de feedback

## Arquitectura

```
MiniAppFeedbackState
├── FeedbackStateRenderer (renderador de estados)
├── FeedbackState (estado de feedback)
├── FeedbackManager (gestor de feedback)
└── FeedbackStateNotifier (notificador de estados)
```

## Flujo de estado de feedback

```
1. MiniAppFeedbackState.render(config)
   └── FeedbackStateRenderer.render(config)
       └── Mostrar formulario
       └── Configurar campos
       └── Retornar FeedbackStateView
   
2. MiniAppFeedbackState.submit(feedback)
   └── FeedbackManager.submit(feedback)
       └── Enviar feedback
       └── Retornar Boolean
```

## Componentes

### MiniAppFeedbackState

```kotlin
class MiniAppFeedbackState(
    private val renderer: FeedbackStateRenderer,
    private val state: FeedbackState,
    private val manager: FeedbackManager,
    private val notifier: FeedbackStateNotifier
) {
    /**
     * Renderiza un estado de feedback.
     */
    @Composable
    fun Render(config: FeedbackStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Envía el feedback.
     */
    suspend fun submit(feedback: FeedbackData): Boolean {
        return manager.submit(feedback)
    }
    
    /**
     * Obtiene la calificación actual.
     */
    fun getRating(): Int {
        return state.getRating()
    }
    
    /**
     * Establece la calificación.
     */
    fun setRating(rating: Int) {
        state.setRating(rating)
        notifier.notifyChanged(rating)
    }
    
    /**
     * Obtiene el comentario actual.
     */
    fun getComment(): String {
        return state.getComment()
    }
    
    /**
     * Establece el comentario.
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
            // Título
            Text(
                text = "Tu opinión es importante",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Calificación
            if (showRating) {
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "¿Cómo calificarías tu experiencia?",
                    style = MaterialTheme.typography.bodyMedium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row {
                    repeat(5) { index ->
                        IconButton(
                            onClick = { /* Establecer calificación */ }
                        ) {
                            Icon(
                                imageVector = if (index < 3) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Star ${index + 1}"
                            )
                        }
                    }
                }
            }
            
            // Comentario
            if (showComment) {
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = "",
                    onValueChange = { },
                    label = { Text("Comentarios") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
            }
            
            // Botón de envío
            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = { /* Enviar feedback */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Enviar feedback")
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
        // Enviar feedback
        return true
    }
}
```

### FeedbackStateNotifier

```kotlin
class FeedbackStateNotifier {
    
    fun notifyChanged(value: Any) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun FeedbackStateScreen(
    viewModel: FeedbackStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppFeedbackState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class FeedbackStateException(message: String) : Exception(message) {
    class InvalidRating(message: String) : FeedbackStateException(message)
    class SubmitFailed(message: String) : FeedbackStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Envío:** < 2s
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Envío eficiente** — envío optimizado
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de calificación** — calificación entre 1 y 5
2. **Validación de comentario** — comentario < 1000 caracteres
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppFeedbackState`
2. Implementar `FeedbackStateRenderer`
3. Implementar `FeedbackState`
4. Implementar `FeedbackManager`
5. Implementar `FeedbackStateNotifier`
6. Tests unitarios
