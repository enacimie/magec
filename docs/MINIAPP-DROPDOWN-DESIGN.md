# Diseño: MiniAppDropdown

## Visión general

El MiniAppDropdown es el componente que gestiona los dropdowns de las mini-apps. Proporciona selección de opciones con búsqueda y filtrado.

## Responsabilidades

1. **Renderizar** dropdowns definidos en YAML
2. **Gestionar** opciones de dropdown
3. **Buscar** opciones en dropdown
4. **Validar** selección de dropdown

## Arquitectura

```
MiniAppDropdown
├── DropdownRenderer (renderizador de dropdowns)
├── DropdownState (estado de dropdown)
├── DropdownSearch (buscador de opciones)
└── DropdownValidator (validador de dropdowns)
```

## Flujo de dropdown

```
1. MiniAppDropdown.render(field)
   └── DropdownRenderer.render(field)
       └── Obtener opciones
       └── Renderizar dropdown
       └── Retornar DropdownView
   
2. MiniAppDropdown.select(option)
   └── DropdownState.select(option)
       └── Establecer valor
       └── Notificar cambio
   
3. MiniAppDropdown.search(query)
   └── DropdownSearch.search(query)
       └── Filtrar opciones
       └── Retornar opciones filtradas
```

## Componentes

### MiniAppDropdown

```kotlin
class MiniAppDropdown(
    private val renderer: DropdownRenderer,
    private val state: DropdownState,
    private val search: DropdownSearch,
    private val validator: DropdownValidator
) {
    /**
     * Renderiza un dropdown.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Selecciona una opción.
     */
    fun select(option: String) {
        state.select(option)
    }
    
    /**
     * Busca opciones.
     */
    fun search(query: String): List<String> {
        return search.search(query)
    }
    
    /**
     * Obtiene la opción seleccionada.
     */
    fun getSelected(): String? {
        return state.getSelected()
    }
    
    /**
     * Valida la selección.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### DropdownRenderer

```kotlin
class DropdownRenderer {
    
    @Composable
    fun Render(field: Field) {
        var expanded by remember { mutableStateOf(false) }
        var selectedOption by remember { mutableStateOf("") }
        
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = selectedOption,
                onValueChange = { },
                readOnly = true,
                label = { Text(field.label) },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                modifier = Modifier.menuAnchor()
            )
            
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                field.values?.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            selectedOption = option
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
```

### DropdownState

```kotlin
class DropdownState {
    private var selected: String? = null
    private var options: List<String> = emptyList()
    
    fun select(option: String) {
        selected = option
    }
    
    fun getSelected(): String? {
        return selected
    }
    
    fun setOptions(options: List<String>) {
        this.options = options
    }
    
    fun getOptions(): List<String> {
        return options
    }
    
    fun clear() {
        selected = null
    }
}
```

### DropdownSearch

```kotlin
class DropdownSearch {
    
    fun search(query: String): List<String> {
        // Buscar opciones según query
        return emptyList()
    }
}
```

### DropdownValidator

```kotlin
class DropdownValidator {
    
    fun validate(state: DropdownState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        val selected = state.getSelected()
        if (selected == null) {
            errors.add(ValidationError(
                field = "dropdown",
                message = "Selection is required"
            ))
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
}

data class ValidationResult(
    val isValid: Boolean,
    val errors: List<ValidationError>
)

data class ValidationError(
    val field: String,
    val message: String
)
```

## Integración con UI

```kotlin
@Composable
fun DropdownScreen(
    viewModel: DropdownViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppDropdown.Render(field)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class DropdownException(message: String) : Exception(message) {
    class InvalidSelection(message: String) : DropdownException(message)
    class SearchFailed(message: String) : DropdownException(message)
    class ValidationFailed(message: String) : DropdownException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Búsqueda:** < 5ms
- **Validación:** < 1ms

### Optimizaciones

1. **Caché de opciones** — opciones en memoria
2. **Búsqueda eficiente** — búsqueda optimizada
3. **Validación incremental** — validar solo cambios

## Seguridad

1. **Validación de selección** — selección válida
2. **Validación de opciones** — opciones válidas
3. **Escape de HTML** — evitar XSS en opciones

## Próximos pasos

1. Implementar `MiniAppDropdown`
2. Implementar `DropdownRenderer`
3. Implementar `DropdownState`
4. Implementar `DropdownSearch`
5. Implementar `DropdownValidator`
6. Tests unitarios
