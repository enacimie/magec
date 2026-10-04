# Diseño: MiniAppLifecycle

## Visión general

El MiniAppLifecycle es el componente que gestiona el ciclo de vida de las mini-apps. Define los estados por los que pasa una mini-app (no instalada, instalada, activa, desactivada, actualizando, etc.) y las transiciones entre ellos.

## Responsabilidades

1. **Definir** los estados de una mini-app
2. **Gestionar** las transiciones entre estados
3. **Notificar** cambios de estado
4. **Persistir** el estado actual

## Estados

```
NOT_INSTALLED → INSTALLING → INSTALLED → ACTIVATING → ACTIVE
                                           ↓
                                       DEACTIVATING → INSTALLED
                                           ↓
                                       UPDATING → INSTALLED
                                           ↓
                                       UNINSTALLING → NOT_INSTALLED
```

## Componentes

### MiniAppLifecycle

```kotlin
class MiniAppLifecycle(
    private val registry: MiniAppRegistry,
    private val manager: MiniAppManager
) {
    private val _states = MutableStateFlow<Map<String, MiniAppState>>(emptyMap())
    val states: StateFlow<Map<String, MiniAppState>> = _states.asStateFlow()
    
    /**
     * Obtiene el estado de una mini-app.
     */
    fun getState(miniAppId: String): MiniAppState {
        return _states.value[miniAppId] ?: MiniAppState.NOT_INSTALLED
    }
    
    /**
     * Verifica si una mini-app está en un estado específico.
     */
    fun isInState(miniAppId: String, state: MiniAppState): Boolean {
        return getState(miniAppId) == state
    }
    
    /**
     * Instala una mini-app.
     */
    suspend fun install(miniAppId: String) {
        transition(miniAppId, MiniAppState.INSTALLING)
        
        try {
            manager.install(miniAppId)
            transition(miniAppId, MiniAppState.INSTALLED)
        } catch (e: Exception) {
            transition(miniAppId, MiniAppState.NOT_INSTALLED)
            throw e
        }
    }
    
    /**
     * Activa una mini-app.
     */
    fun activate(miniAppId: String) {
        transition(miniAppId, MiniAppState.ACTIVATING)
        registry.toggle(miniAppId)
        transition(miniAppId, MiniAppState.ACTIVE)
    }
    
    /**
     * Desactiva una mini-app.
     */
    fun deactivate(miniAppId: String) {
        transition(miniAppId, MiniAppState.DEACTIVATING)
        registry.toggle(miniAppId)
        transition(miniAppId, MiniAppState.INSTALLED)
    }
    
    /**
     * Actualiza una mini-app.
     */
    suspend fun update(miniAppId: String) {
        transition(miniAppId, MiniAppState.UPDATING)
        
        try {
            manager.update(miniAppId)
            transition(miniAppId, MiniAppState.INSTALLED)
        } catch (e: Exception) {
            transition(miniAppId, MiniAppState.INSTALLED)
            throw e
        }
    }
    
    /**
     * Desinstala una mini-app.
     */
    suspend fun uninstall(miniAppId: String) {
        transition(miniAppId, MiniAppState.UNINSTALLING)
        
        try {
            manager.uninstall(miniAppId)
            transition(miniAppId, MiniAppState.NOT_INSTALLED)
        } catch (e: Exception) {
            transition(miniAppId, MiniAppState.INSTALLED)
            throw e
        }
    }
    
    /**
     * Transiciona una mini-app a un nuevo estado.
     */
    private fun transition(miniAppId: String, newState: MiniAppState) {
        val current = _states.value.toMutableMap()
        current[miniAppId] = newState
        _states.value = current
    }
}
```

### MiniAppState

```kotlin
enum class MiniAppState {
    NOT_INSTALLED,
    INSTALLING,
    INSTALLED,
    ACTIVATING,
    ACTIVE,
    DEACTIVATING,
    UPDATING,
    UNINSTALLING
}
```

## Integración con UI

```kotlin
@Composable
fun MiniAppDetailScreen(
    miniAppId: String,
    viewModel: MiniAppDetailViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    
    when (state) {
        MiniAppState.NOT_INSTALLED -> {
            InstallButton(onClick = { viewModel.install() })
        }
        MiniAppState.INSTALLING -> {
            LoadingButton(text = "Instalando...")
        }
        MiniAppState.INSTALLED -> {
            ActivateButton(onClick = { viewModel.activate() })
        }
        MiniAppState.ACTIVATING -> {
            LoadingButton(text = "Activando...")
        }
        MiniAppState.ACTIVE -> {
            DeactivateButton(onClick = { viewModel.deactivate() })
        }
        MiniAppState.DEACTIVATING -> {
            LoadingButton(text = "Desactivando...")
        }
        MiniAppState.UPDATING -> {
            LoadingButton(text = "Actualizando...")
        }
        MiniAppState.UNINSTALLING -> {
            LoadingButton(text = "Desinstalando...")
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class LifecycleException(message: String) : Exception(message) {
    class InvalidTransition(message: String) : LifecycleException(message)
    class StateNotFound(message: String) : LifecycleException(message)
    class TransitionFailed(message: String) : LifecycleException(message)
}
```

## Rendimiento

### Objetivos

- **Transición de estado:** < 5ms
- **Notificación:** < 1ms
- **Persistencia:** < 10ms

### Optimizaciones

1. **StateFlow** — estado reactivo eficiente
2. **Transiciones atómicas** — sin estados inconsistentes
3. **Persistencia asíncrona** — no bloquear UI

## Seguridad

1. **Validación de transiciones** — solo transiciones válidas
2. **Límite de tiempo** — timeout en operaciones largas
3. **Rollback** — revertir en caso de error

## Próximos pasos

1. Implementar `MiniAppLifecycle`
2. Integrar con `MiniAppManager`
3. Integrar con UI
4. Tests unitarios
