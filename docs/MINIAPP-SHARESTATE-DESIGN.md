# Diseño: MiniAppShareState

## Visión general

El MiniAppShareState es el componente que gestiona los estados de compartir de las mini-apps. Proporciona diálogos de compartir con opciones y acciones.

## Responsabilidades

1. **Renderizar** estados de compartir definidos en YAML
2. **Mostrar** opciones de compartir
3. **Gestionar** acción de compartir
4. **Notificar** cambios de compartir

## Arquitectura

```
MiniAppShareState
├── ShareStateRenderer (renderador de estados)
├── ShareState (estado de compartir)
├── ShareActionManager (gestor de acciones)
└── ShareStateNotifier (notificador de estados)
```

## Flujo de estado de compartir

```
1. MiniAppShareState.render(config)
   └── ShareStateRenderer.render(config)
       └── Mostrar opciones de compartir
       └── Mostrar acción
       └── Retornar ShareStateView
   
2. MiniAppShareState.share(data)
   └── ShareActionManager.share(data)
       └── Compartir contenido
       └── Retornar Boolean
```

## Componentes

### MiniAppShareState

```kotlin
class MiniAppShareState(
    private val renderer: ShareStateRenderer,
    private val state: ShareState,
    private val actionManager: ShareActionManager,
    private val notifier: ShareStateNotifier
) {
    /**
     * Renderiza un estado de compartir.
     */
    @Composable
    fun Render(config: ShareStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Comparte contenido.
     */
    suspend fun share(data: ShareData): Boolean {
        return actionManager.share(data)
    }
    
    /**
     * Obtiene el contenido a compartir.
     */
    fun getShareContent(): ShareData? {
        return state.getShareContent()
    }
    
    /**
     * Establece el contenido a compartir.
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
            // Título
            Text(
                text = "Compartir",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Opciones de compartir
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Compartir en redes sociales
                IconButton(
                    onClick = { /* Compartir en Facebook */ }
                ) {
                    Icon(Icons.Default.Facebook, "Facebook")
                }
                
                IconButton(
                    onClick = { /* Compartir en Twitter */ }
                ) {
                    Icon(Icons.Default.Share, "Twitter")
                }
                
                IconButton(
                    onClick = { /* Compartir en WhatsApp */ }
                ) {
                    Icon(Icons.Default.Chat, "WhatsApp")
                }
            }
            
            // Copiar enlace
            if (showCopyLink) {
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedButton(
                    onClick = { /* Copiar enlace */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copiar enlace")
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
        // Compartir contenido
        return true
    }
}
```

### ShareStateNotifier

```kotlin
class ShareStateNotifier {
    
    fun notifyChanged(data: ShareData) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ShareStateScreen(
    viewModel: ShareStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppShareState.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class ShareStateException(message: String) : Exception(message) {
    class ShareFailed(message: String) : ShareStateException(message)
    class InvalidData(message: String) : ShareStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Compartir:** Depende del contenido
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Compartir eficiente** — compartir optimizado
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de datos** — datos válidos
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppShareState`
2. Implementar `ShareStateRenderer`
3. Implementar `ShareState`
4. Implementar `ShareActionManager`
5. Implementar `ShareStateNotifier`
6. Tests unitarios
