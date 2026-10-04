# Diseño: MiniAppButton

## Visión general

El MiniAppButton es el componente que gestiona los botones de las mini-apps. Proporciona botones con diferentes estilos, estados y acciones.

## Responsabilidades

1. **Renderizar** botones definidos en YAML
2. **Gestionar** estados de botón
3. **Manejar** acciones de botón
4. **Validar** visibilidad y habilitación

## Arquitectura

```
MiniAppButton
├── ButtonRenderer (renderizador de botones)
├── ButtonState (estado de botón)
├── ButtonActionManager (gestor de acciones)
└── ButtonValidator (validador de botones)
```

## Flujo de botón

```
1. MiniAppButton.render(action)
   └── ButtonRenderer.render(action)
       └── Verificar visibilidad
       └── Verificar habilitación
       └── Renderizar botón
       └── Retornar ButtonView
   
2. MiniAppButton.execute(action)
   └── ButtonActionManager.execute(action)
       └── Navegar
       └── Guardar
       └── Eliminar
       └── Personalizado
```

## Componentes

### MiniAppButton

```kotlin
class MiniAppButton(
    private val renderer: ButtonRenderer,
    private val state: ButtonState,
    private val actionManager: ButtonActionManager,
    private val validator: ButtonValidator
) {
    /**
     * Renderiza un botón.
     */
    @Composable
    fun Render(action: Action) {
        renderer.Render(action)
    }
    
    /**
     * Ejecuta la acción de un botón.
     */
    suspend fun execute(action: Action) {
        actionManager.execute(action)
    }
    
    /**
     * Verifica si un botón es visible.
     */
    fun isVisible(action: Action): Boolean {
        return validator.isVisible(action)
    }
    
    /**
     * Verifica si un botón está habilitado.
     */
    fun isEnabled(action: Action): Boolean {
        return validator.isEnabled(action)
    }
}
```

### ButtonRenderer

```kotlin
class ButtonRenderer {
    
    @Composable
    fun Render(action: Action) {
        when (action.style) {
            ButtonStyle.PRIMARY -> PrimaryButton(action)
            ButtonStyle.SECONDARY -> SecondaryButton(action)
            ButtonStyle.OUTLINED -> OutlinedButton(action)
            ButtonStyle.TEXT -> TextButton(action)
            ButtonStyle.FAB -> FloatingActionButton(action)
        }
    }
    
    @Composable
    private fun PrimaryButton(action: Action) {
        Button(
            onClick = { /* Ejecutar acción */ },
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun SecondaryButton(action: Action) {
        Button(
            onClick = { /* Ejecutar acción */ },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary
            ),
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun OutlinedButton(action: Action) {
        OutlinedButton(
            onClick = { /* Ejecutar acción */ },
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun TextButton(action: Action) {
        TextButton(
            onClick = { /* Ejecutar acción */ },
            enabled = action.enabled
        ) {
            Text(action.label ?: "")
        }
    }
    
    @Composable
    private fun FloatingActionButton(action: Action) {
        FloatingActionButton(
            onClick = { /* Ejecutar acción */ }
        ) {
            Icon(
                imageVector = getIcon(action.icon),
                contentDescription = action.label
            )
        }
    }
    
    private fun getIcon(iconName: String?): ImageVector {
        return when (iconName) {
            "add" -> Icons.Default.Add
            "edit" -> Icons.Default.Edit
            "delete" -> Icons.Default.Delete
            "share" -> Icons.Default.Share
            else -> Icons.Default.Star
        }
    }
}

enum class ButtonStyle {
    PRIMARY,
    SECONDARY,
    OUTLINED,
    TEXT,
    FAB
}
```

### ButtonState

```kotlin
class ButtonState {
    private var isLoading = false
    private var isEnabled = true
    
    fun setLoading(loading: Boolean) {
        isLoading = loading
    }
    
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
    }
    
    fun isLoading(): Boolean {
        return isLoading
    }
    
    fun isEnabled(): Boolean {
        return isEnabled
    }
}
```

### ButtonActionManager

```kotlin
class ButtonActionManager(
    private val navController: NavController,
    private val pluginRegistry: PluginRegistry
) {
    suspend fun execute(action: Action) {
        when (action.type) {
            ActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            ActionType.BACK -> navController.popBackStack()
            ActionType.SAVE -> { /* Guardar */ }
            ActionType.DELETE -> { /* Eliminar */ }
            ActionType.SET -> { /* Establecer valor */ }
            ActionType.CALL_PLUGIN -> {
                pluginRegistry.dispatchAction(
                    "${action.field}.${action.route}",
                    ActionInput()
                )
            }
            ActionType.OPEN_URL -> { /* Abrir URL */ }
            ActionType.SHARE -> { /* Compartir */ }
            ActionType.LOGOUT -> { /* Cerrar sesión */ }
            ActionType.SHOW_SNACKBAR -> { /* Mostrar snackbar */ }
            ActionType.SHOW_DIALOG -> { /* Mostrar diálogo */ }
            ActionType.REFRESH -> { /* Actualizar */ }
            ActionType.SUBMIT_FORM -> { /* Enviar formulario */ }
        }
    }
}
```

### ButtonValidator

```kotlin
class ButtonValidator {
    
    fun isVisible(action: Action): Boolean {
        // Verificar visibilidad según visibleIf
        return true
    }
    
    fun isEnabled(action: Action): Boolean {
        // Verificar habilitación según enabledIf
        return action.enabled
    }
}
```

## Integración con UI

```kotlin
@Composable
fun ButtonScreen(
    viewModel: ButtonViewModel = koinViewModel()
) {
    val actions by viewModel.actions.collectAsState()
    
    Column {
        actions.forEach { action ->
            MiniAppButton.Render(action)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class ButtonException(message: String) : Exception(message) {
    class RenderFailed(message: String) : ButtonException(message)
    class ActionFailed(message: String) : ButtonException(message)
    class InvalidState(message: String) : ButtonException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Acción:** < 10ms
- **Validación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Renderizado condicional** — solo renderizar si es visible
3. **Validación eficiente** — validación optimizada

## Seguridad

1. **Validación de acción** — acción válida
2. **Validación de visibilidad** — visibleIf válido
3. **Validación de habilitación** — enabledIf válido

## Próximos pasos

1. Implementar `MiniAppButton`
2. Implementar `ButtonRenderer`
3. Implementar `ButtonState`
4. Implementar `ButtonActionManager`
5. Implementar `ButtonValidator`
6. Tests unitarios
