# Diseño: MiniAppMaintenanceState

## Visión general

El MiniAppMaintenanceState es el componente que gestiona los estados de mantenimiento de las mini-apps. Proporciona pantallas de mantenimiento con mensajes y tiempo estimado.

## Responsabilidades

1. **Renderizar** estados de mantenimiento definidos en YAML
2. **Mostrar** mensaje de mantenimiento
3. **Gestionar** tiempo de mantenimiento
4. **Notificar** cambios de mantenimiento

## Arquitectura

```
MiniAppMaintenanceState
├── MaintenanceStateRenderer (renderador de estados)
├── MaintenanceState (estado de mantenimiento)
├── MaintenanceManager (gestor de mantenimiento)
└── MaintenanceStateNotifier (notificador de estados)
```

## Flujo de estado de mantenimiento

```
1. MiniAppMaintenanceState.render(config)
   └── MaintenanceStateRenderer.render(config)
       └── Mostrar mensaje de mantenimiento
       └── Mostrar tiempo estimado
       └── Retornar MaintenanceStateView
   
2. MiniAppMaintenanceState.checkStatus()
   └── MaintenanceManager.check()
       └── Verificar estado de mantenimiento
       └── Retornar Boolean
```

## Componentes

### MiniAppMaintenanceState

```kotlin
class MiniAppMaintenanceState(
    private val renderer: MaintenanceStateRenderer,
    private val state: MaintenanceState,
    private val manager: MaintenanceManager,
    private val notifier: MaintenanceStateNotifier
) {
    /**
     * Renderiza un estado de mantenimiento.
     */
    @Composable
    fun Render(config: MaintenanceStateConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Verifica el estado de mantenimiento.
     */
    suspend fun checkStatus(): Boolean {
        return manager.check()
    }
    
    /**
     * Obtiene el mensaje de mantenimiento.
     */
    fun getMessage(): String {
        return state.getMessage()
    }
    
    /**
     * Establece el mensaje de mantenimiento.
     */
    fun setMessage(message: String) {
        state.setMessage(message)
        notifier.notifyChanged(message)
    }
    
    /**
     * Verifica si está en mantenimiento.
     */
    fun isUnderMaintenance(): Boolean {
        return state.isUnderMaintenance()
    }
}

data class MaintenanceStateConfig(
    val showEstimatedTime: Boolean = true
}
```

### MaintenanceStateRenderer

```kotlin
class MaintenanceStateRenderer {
    
    @Composable
    fun Render(config: MaintenanceStateConfig?) {
        val showEstimatedTime = config?.showEstimatedTime ?: true
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icono
            Icon(
                imageVector = Icons.Default.Build,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Título
            Text(
                text = "Mantenimiento programado",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            
            // Mensaje
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Estamos realizando mejoras para ti. Vuelve pronto.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // Tiempo estimado
            if (showEstimatedTime) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Tiempo estimado: 30 minutos",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
```

### MaintenanceState

```kotlin
class MaintenanceState {
    private var isUnderMaintenance = false
    private var message = ""
    
    fun setUnderMaintenance(underMaintenance: Boolean) {
        isUnderMaintenance = underMaintenance
    }
    
    fun isUnderMaintenance(): Boolean {
        return isUnderMaintenance
    }
    
    fun setMessage(message: String) {
        this.message = message
    }
    
    fun getMessage(): String {
        return message
    }
}
```

### MaintenanceManager

```kotlin
class MaintenanceManager(
    private val httpClient: HttpClient
) {
    suspend fun check(): Boolean {
        // Verificar estado de mantenimiento
        return false
    }
}
```

### MaintenanceStateNotifier

```kotlin
class MaintenanceStateNotifier {
    
    fun notifyChanged(message: String) {
        // Notificar cambio de mantenimiento
    }
}
```

## Integración con UI

```kotlin
@Composable
fun MaintenanceStateScreen(
    viewModel: MaintenanceStateViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    val isUnderMaintenance by viewModel.isUnderMaintenance.collectAsState()
    
    if (isUnderMaintenance) {
        MiniAppMaintenanceState.Render(config)
    }
}
```

## Manejo de errores

```kotlin
sealed class MaintenanceStateException(message: String) : Exception(message) {
    class CheckFailed(message: String) : MaintenanceStateException(message)
    class InvalidState(message: String) : MaintenanceStateException(message)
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

1. **Validación de estado** — estado válido
2. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppMaintenanceState`
2. Implementar `MaintenanceStateRenderer`
3. Implementar `MaintenanceState`
4. Implementar `MaintenanceManager`
5. Implementar `MaintenanceStateNotifier`
6. Tests unitarios
