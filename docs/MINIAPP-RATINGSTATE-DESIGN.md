# Diseño: MiniAppRatingState

## Visión general

El MiniAppRatingState es el componente que gestiona los estados de calificación de las mini-apps. Proporciona formularios de calificación con estrellas y comentarios.

## Responsabilidades

1. **Renderizar** estados de calificación definidos en YAML
2. **Mostrar** formulario de calificación
3. **Gestionar** envío de calificación
4. **Notificar** cambios de calificación

## Arquitectura

```
MiniAppRatingState
├── RatingStateRenderer (renderador de estados)
├── RatingState (estado de calificación)
├── RatingManager (gestor de calificación)
└── RatingStateNotifier (notificador de estados)
```

## Flujo de estado de calificación

```
1. MiniAppRatingState.render(config)
   └── RatingStateRenderer.render(config)
       └── Mostrar formulario
       └── Configurar campos
       └── Retornar RatingStateView
   
2. MiniAppRatingState.submit(rating)
   └── RatingManager.submit(rating)
       └── Enviar calificación
       └── Retornar Boolean
```

## Componentes

### MiniAppRatingState

```kotlin
class MiniAppRatingState(
    private val renderer: RatingStateRenderer,
    private val state: RatingState,
    private val manager: RatingManager,
    private val notifier: RatingStateNotifier
) {
    /**
     * Renderiza un estado de calificación.
     */
    @Composable
    fun Render(config: RatingStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Envía la calificación.
     */
    suspend fun submit(rating: RatingData): Boolean {
        return manager.submit(rating)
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
            // Título
            Text(
                text = "Califica tu experiencia",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Estrellas
            Spacer(modifier = Modifier.height(16.dp))
            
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
                onClick = { /* Enviar calificación */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Enviar calificación")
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
        // Enviar calificación
        return true
    }
}
```

### RatingStateNotifier

```kotlin
class RatingStateNotifier {
    
    fun notifyChanged(value: Any) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun RatingStateScreen(
    viewModel: RatingStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppRatingState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class RatingStateException(message: String) : Exception(message) {
    class InvalidRating(message: String) : RatingStateException(message)
    class SubmitFailed(message: String) : RatingStateException(message)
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

1. Implementar `MiniAppRatingState`
2. Implementar `RatingStateRenderer`
3. Implementar `RatingState`
4. Implementar `RatingManager`
5. Implementar `RatingStateNotifier`
6. Tests unitarios
