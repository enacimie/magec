# Diseño: MiniAppSettings

## Visión general

El MiniAppSettings es el componente que gestiona las pantallas de configuración de las mini-apps. Proporciona renderizado de secciones y campos de configuración.

## Responsabilidades

1. **Renderizar** pantallas de configuración definidas en YAML
2. **Gestionar** valores de configuración
3. **Validar** valores de configuración
4. **Persistir** cambios de configuración

## Arquitectura

```
MiniAppSettings
├── SettingsRenderer (renderizador de configuración)
├── SettingsValidator (validador de configuración)
├── SettingsState (estado de configuración)
└── SettingsPersister (persistencia de configuración)
```

## Flujo de configuración

```
1. MiniAppSettings.render(screen)
   └── SettingsRenderer.render(screen)
       └── Obtener secciones
       └── Renderizar campos
       └── Aplicar valores actuales
       └── Retornar SettingsView
   
2. MiniAppSettings.setValue(key, value)
   └── SettingsState.setValue(key, value)
       └── Validar valor
       └── Guardar valor
       └── Notificar cambio
   
3. MiniAppSettings.save()
   └── SettingsPersister.save()
       └── Persistir todos los valores
       └── Retornar Boolean
```

## Componentes

### MiniAppSettings

```kotlin
class MiniAppSettings(
    private val renderer: SettingsRenderer,
    private val validator: SettingsValidator,
    private val state: SettingsState,
    private val persister: SettingsPersister
) {
    /**
     * Renderiza una pantalla de configuración.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Establece un valor de configuración.
     */
    fun setValue(key: String, value: Any?) {
        state.setValue(key, value)
    }
    
    /**
     * Obtiene un valor de configuración.
     */
    fun getValue(key: String): Any? {
        return state.getValue(key)
    }
    
    /**
     * Guarda la configuración.
     */
    fun save(): Boolean {
        return persister.save()
    }
    
    /**
     * Valida la configuración.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### SettingsRenderer

```kotlin
class SettingsRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        LazyColumn {
            items(screen.sections) { section ->
                SettingsSection(
                    title = section.title,
                    fields = section.fields
                )
            }
        }
    }
    
    @Composable
    private fun SettingsSection(
        title: String,
        fields: List<String>
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp)
            )
            
            fields.forEach { field ->
                SettingsField(field = field)
            }
        }
    }
    
    @Composable
    private fun SettingsField(field: String) {
        // Renderizar campo según tipo
    }
}
```

### SettingsValidator

```kotlin
class SettingsValidator {
    
    fun validate(state: SettingsState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        state.getFields().forEach { (key, value) ->
            // Validar cada campo
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
}
```

### SettingsState

```kotlin
class SettingsState {
    private val values = mutableMapOf<String, Any?>()
    
    fun setValue(key: String, value: Any?) {
        values[key] = value
    }
    
    fun getValue(key: String): Any? {
        return values[key]
    }
    
    fun getFields(): Map<String, Any?> {
        return values.toMap()
    }
    
    fun clear() {
        values.clear()
    }
}
```

### SettingsPersister

```kotlin
class SettingsPersister(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_settings", Context.MODE_PRIVATE)
    
    fun save(): Boolean {
        return try {
            // Persistir todos los valores
            true
        } catch (e: Exception) {
            false
        }
    }
    
    fun load(): Map<String, Any?> {
        // Cargar todos los valores
        return emptyMap()
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = koinViewModel()
) {
    val sections by viewModel.sections.collectAsState()
    val values by viewModel.values.collectAsState()
    
    LazyColumn {
        items(sections) { section ->
            SettingsSection(
                title = section.title,
                fields = section.fields,
                values = values,
                onValueChange = { key, value -> viewModel.setValue(key, value) }
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class SettingsException(message: String) : Exception(message) {
    class RenderFailed(message: String) : SettingsException(message)
    class ValidationFailed(message: String) : SettingsException(message)
    class SaveFailed(message: String) : SettingsException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Validación:** < 10ms
- **Persistencia:** < 20ms

### Optimizaciones

1. **Caché de valores** — valores en memoria
2. **Validación incremental** — validar solo cambios
3. **Persistencia asíncrona** — no bloquear UI

## Seguridad

1. **Validación de valores** — valores válidos
2. **Límite de tamaño** — valores < 1KB
3. **Escape de HTML** — evitar XSS

## Próximos pasos

1. Implementar `MiniAppSettings`
2. Implementar `SettingsRenderer`
3. Implementar `SettingsValidator`
4. Implementar `SettingsState`
5. Implementar `SettingsPersister`
6. Tests unitarios
