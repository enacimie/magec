# Diseño: MiniAppFeatureFlagState

## Visión general

El MiniAppFeatureFlagState es el componente que gestiona los estados de feature flags de las mini-apps. Proporciona verificación de feature flags con fallback y acciones.

## Responsabilidades

1. **Renderizar** estados de feature flags definidos en YAML
2. **Mostrar** estado de feature flag
3. **Gestionar** verificación de feature flags
4. **Notificar** cambios de feature flags

## Arquitectura

```
MiniAppFeatureFlagState
├── FeatureFlagStateRenderer (renderador de estados)
├── FeatureFlagState (estado de feature flag)
├── FeatureFlagManager (gestor de feature flags)
└── FeatureFlagStateNotifier (notificador de estados)
```

## Flujo de estado de feature flag

```
1. MiniAppFeatureFlagState.render(flag, config)
   └── FeatureFlagStateRenderer.render(flag, config)
       └── Mostrar estado de feature flag
       └── Mostrar acción
       └── Retornar FeatureFlagStateView
   
2. MiniAppFeatureFlagState.check(flag)
   └── FeatureFlagManager.check(flag)
       └── Verificar feature flag
       └── Retornar Boolean
```

## Componentes

### MiniAppFeatureFlagState

```kotlin
class MiniAppFeatureFlagState(
    private val renderer: FeatureFlagStateRenderer,
    private val state: FeatureFlagState,
    private val manager: FeatureFlagManager,
    private val notifier: FeatureFlagStateNotifier
) {
    /**
     * Renderiza un estado de feature flag.
     */
    @Composable
    fun Render(flag: String, config: FeatureFlagStateConfig? = null) {
        renderer.Render(flag, config)
    }
    
    /**
     * Verifica un feature flag.
     */
    suspend fun check(flag: String): Boolean {
        return manager.check(flag)
    }
    
    /**
     * Obtiene el estado de un feature flag.
     */
    fun isEnabled(flag: String): Boolean {
        return state.isEnabled(flag)
    }
    
    /**
     * Establece el estado de un feature flag.
     */
    fun setEnabled(flag: String, enabled: Boolean) {
        state.setEnabled(flag, enabled)
        notifier.notifyChanged(flag, enabled)
    }
}

data class FeatureFlagStateConfig(
    val showEnableButton: Boolean = true
}
```

### FeatureFlagStateRenderer

```kotlin
class FeatureFlagStateRenderer {
    
    @Composable
    fun Render(flag: String, config: FeatureFlagStateConfig?) {
        val showEnableButton = config?.showEnableButton ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Nueva función disponible",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Mensaje
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Esta función está disponible en tu cuenta. Actívala para empezar a usarla.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Acción de activar
            if (showEnableButton) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* Activar feature flag */ }
                ) {
                    Text("Activar función")
                }
            }
        }
    }
}
```

### FeatureFlagState

```kotlin
class FeatureFlagState {
    private val enabledFlags = mutableSetOf<String>()
    
    fun setEnabled(flag: String, enabled: Boolean) {
        if (enabled) {
            enabledFlags.add(flag)
        } else {
            enabledFlags.remove(flag)
        }
    }
    
    fun isEnabled(flag: String): Boolean {
        return enabledFlags.contains(flag)
    }
}
```

### FeatureFlagManager

```kotlin
class FeatureFlagManager(
    private val httpClient: HttpClient
) {
    suspend fun check(flag: String): Boolean {
        // Verificar feature flag
        return false
    }
}
```

### FeatureFlagStateNotifier

```kotlin
class FeatureFlagStateNotifier {
    
    fun notifyChanged(flag: String, enabled: Boolean) {
        // Notificar cambio de feature flag
    }
}
```

## Integración con UI

```kotlin
@Composable
fun FeatureFlagStateScreen(
    viewModel: FeatureFlagStateViewModel = koinViewModel()
) {
    val flag by viewModel.flag.collectAsState()
    val config by viewModel.config.collectAsState()
    
    MiniAppFeatureFlagState.Render(flag, config)
}
```

## Manejo de errores

```kotlin
sealed class FeatureFlagStateException(message: String) : Exception(message) {
    class CheckFailed(message: String) : FeatureFlagStateException(message)
    class InvalidFlag(message: String) : FeatureFlagStateException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Verificación:** < 100ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Verificación eficiente** — verificación optimizada
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de flag** — flag válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppFeatureFlagState`
2. Implementar `FeatureFlagStateRenderer`
3. Implementar `FeatureFlagState`
4. Implementar `FeatureFlagManager`
5. Implementar `FeatureFlagStateNotifier`
6. Tests unitarios
