# Design: MiniAppSettings

## Overview

The MiniAppSettings manages the screens of configuration for mini-apps. It provides sections rendered and fields of configuration.

## Responsibilities

1. **Render** screens of configuration defined in YAML
2. **Manage** values of configuration
3. **Validate** values of configuration
4. **Persist** configuration changes

## Architecture

```
MiniAppSettings
├── SettingsRenderer (renderer of configuration)
├── SettingsValidator (validator of configuration)
├── SettingsState (state of configuration)
└── SettingsPersister (persistencia of configuration)
```

## Flow of configuration

```
1. MiniAppSettings.render(screen)
   └── SettingsRenderer.render(screen)
       └── Get sections
       └── Render fields
       └── Apply values actuales
       └── Return SettingsView
   
2. MiniAppSettings.setValue(key, value)
   └── SettingsState.setValue(key, value)
       └── Validate value
       └── Save value
       └── Notify change
   
3. MiniAppSettings.save()
   └── SettingsPersister.save()
       └── Persist all the values
       └── Return Boolean
```

## Components

### MiniAppSettings

```kotlin
class MiniAppSettings(
    private val renderer: SettingsRenderer,
    private val validator: SettingsValidator,
    private val state: SettingsState,
    private val persister: SettingsPersister
) {
    /**
     * Renders a screen of configuration.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Sets a value of configuration.
     */
    fun setValue(key: String, value: Any?) {
        state.setValue(key, value)
    }
    
    /**
     * Returns a value of configuration.
     */
    fun getValue(key: String): Any? {
        return state.getValue(key)
    }
    
    /**
     * Saves the configuration.
     */
    fun save(): Boolean {
        return persister.save()
    }
    
    /**
     * Validates the configuration.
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
        // Render field per type
    }
}
```

### SettingsValidator

```kotlin
class SettingsValidator {
    
    fun validate(state: SettingsState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        state.getFields().forEach { (key, value) ->
            // Validate each field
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
            // Persist all the values
            true
        } catch (e: Exception) {
            false
        }
    }
    
    fun load(): Map<String, Any?> {
        // Load all the values
        return emptyMap()
    }
}
```

## UI integration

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

## Error handling

```kotlin
sealed class SettingsException(message: String) : Exception(message) {
    class RenderFailed(message: String) : SettingsException(message)
    class ValidationFailed(message: String) : SettingsException(message)
    class SaveFailed(message: String) : SettingsException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Validation:** < 10ms
- **Persistencia:** < 20ms

### Optimizations

1. **values cache** - values in memory
2. **incremental validation** - validate only changes
3. **asynchronous persistencia** - do not block the UI

## Security

1. **values validation** - values valid
2. **size limit** - values < 1KB
3. **HTML escape** - avoid XSS

## Next steps

1. Implement `MiniAppSettings`
2. Implement `SettingsRenderer`
3. Implement `SettingsValidator`
4. Implement `SettingsState`
5. Implement `SettingsPersister`
6. Tests unitarios
