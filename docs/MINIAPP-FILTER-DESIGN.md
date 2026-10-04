# Diseño: MiniAppFilter

## Visión general

El MiniAppFilter es el componente que gestiona los filtros de las mini-apps. Proporciona renderizado de filtros de chips, selección, rango de fechas y toggles.

## Responsabilidades

1. **Renderizar** filtros definidos en YAML
2. **Gestionar** estado de filtros
3. **Aplicar** filtros a listas
4. **Validar** valores de filtros

## Arquitectura

```
MiniAppFilter
├── FilterRenderer (renderizador de filtros)
├── FilterState (estado de filtros)
├── FilterApplier (aplicador de filtros)
└── FilterValidator (validador de filtros)
```

## Flujo de filtro

```
1. MiniAppFilter.render(screen)
   └── FilterRenderer.render(screen)
       └── Obtener filtros
       └── Renderizar cada filtro
       └── Retornar FilterView
   
2. MiniAppFilter.apply(filter)
   └── FilterApplier.apply(filter)
       └── Aplicar filtro a lista
       └── Retornar lista filtrada
   
3. MiniAppFilter.clear()
   └── FilterState.clear()
       └── Limpiar todos los filtros
       └── Retornar lista sin filtrar
```

## Componentes

### MiniAppFilter

```kotlin
class MiniAppFilter(
    private val renderer: FilterRenderer,
    private val state: FilterState,
    private val applier: FilterApplier,
    private val validator: FilterValidator
) {
    /**
     * Renderiza los filtros de una pantalla.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Aplica un filtro.
     */
    fun apply(filter: FilterConfig, value: Any?) {
        state.setValue(filter.field, value)
        applier.apply(filter, value)
    }
    
    /**
     * Limpia todos los filtros.
     */
    fun clear() {
        state.clear()
        applier.clear()
    }
    
    /**
     * Obtiene los valores de los filtros.
     */
    fun getFilterValues(): Map<String, Any?> {
        return state.getValues()
    }
    
    /**
     * Valida los valores de los filtros.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
}
```

### FilterRenderer

```kotlin
class FilterRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        Column {
            screen.filter.forEach { filter ->
                when (filter.type) {
                    FilterType.CHIPS -> ChipsFilter(filter)
                    FilterType.SELECT -> SelectFilter(filter)
                    FilterType.DATE_RANGE -> DateRangeFilter(filter)
                    FilterType.TOGGLE -> ToggleFilter(filter)
                }
            }
        }
    }
    
    @Composable
    private fun ChipsFilter(filter: FilterConfig) {
        Column {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall
            )
            
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filter.values ?: emptyList()) { value ->
                    FilterChip(
                        selected = false,
                        onClick = { },
                        label = { Text(value) }
                    )
                }
            }
        }
    }
    
    @Composable
    private fun SelectFilter(filter: FilterConfig) {
        Column {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall
            )
            
            // Dropdown para selección
        }
    }
    
    @Composable
    private fun DateRangeFilter(filter: FilterConfig) {
        Column {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall
            )
            
            // DatePicker para rango
        }
    }
    
    @Composable
    private fun ToggleFilter(filter: FilterConfig) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = filter.field,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            
            Switch(
                checked = false,
                onCheckedChange = { }
            )
        }
    }
}
```

### FilterState

```kotlin
class FilterState {
    private val values = mutableMapOf<String, Any?>()
    
    fun setValue(field: String, value: Any?) {
        values[field] = value
    }
    
    fun getValue(field: String): Any? {
        return values[field]
    }
    
    fun getValues(): Map<String, Any?> {
        return values.toMap()
    }
    
    fun clear() {
        values.clear()
    }
}
```

### FilterApplier

```kotlin
class FilterApplier {
    
    fun apply(filter: FilterConfig, value: Any?) {
        // Aplicar filtro a la lista
    }
    
    fun clear() {
        // Limpiar todos los filtros
    }
}
```

### FilterValidator

```kotlin
class FilterValidator {
    
    fun validate(state: FilterState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        state.getValues().forEach { (field, value) ->
            // Validar cada filtro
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
fun FilterScreen(
    viewModel: FilterViewModel = koinViewModel()
) {
    val filters by viewModel.filters.collectAsState()
    val filterValues by viewModel.filterValues.collectAsState()
    
    Column {
        filters.forEach { filter ->
            FilterItem(
                filter = filter,
                value = filterValues[filter.field],
                onValueChange = { viewModel.apply(filter, it) }
            )
        }
        
        Button(
            onClick = { viewModel.clear() }
        ) {
            Text("Limpiar filtros")
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class FilterException(message: String) : Exception(message) {
    class InvalidFilter(message: String) : FilterException(message)
    class ApplyFailed(message: String) : FilterException(message)
    class ValidationFailed(message: String) : FilterException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Aplicación:** < 10ms
- **Validación:** < 5ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Aplicación incremental** — aplicar solo cambios
3. **Validación eficiente** — validación optimizada

## Seguridad

1. **Validación de valores** — valores válidos
2. **Límite de tamaño** — valores < 1KB
3. **Escape de HTML** — evitar XSS

## Próximos pasos

1. Implementar `MiniAppFilter`
2. Implementar `FilterRenderer`
3. Implementar `FilterState`
4. Implementar `FilterApplier`
5. Implementar `FilterValidator`
6. Tests unitarios
