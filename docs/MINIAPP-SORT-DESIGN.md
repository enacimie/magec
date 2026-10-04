# Diseño: MiniAppSort

## Visión general

El MiniAppSort es el componente que gestiona la ordenación de las mini-apps. Proporciona ordenación ascendente y descendente por cualquier campo.

## Responsabilidades

1. **Ordenar** listas de mini-apps
2. **Gestionar** estado de ordenación
3. **Validar** campos de ordenación
4. **Notificar** cambios de ordenación

## Arquitectura

```
MiniAppSort
├── SortEngine (motor de ordenación)
├── SortState (estado de ordenación)
├── SortValidator (validador de ordenación)
└── SortNotifier (notificador de ordenación)
```

## Flujo de ordenación

```
1. MiniAppSort.sort(field, order)
   └── SortEngine.sort(field, order)
       └── Validar campo
       └── Ordenar lista
       └── Retornar lista ordenada
   
2. MiniAppSort.clear()
   └── SortState.clear()
       └── Limpiar ordenación
       └── Retornar lista sin ordenar
```

## Componentes

### MiniAppSort

```kotlin
class MiniAppSort(
    private val engine: SortEngine,
    private val state: SortState,
    private val validator: SortValidator,
    private val notifier: SortNotifier
) {
    /**
     * Ordena una lista.
     */
    fun sort(field: String, order: SortOrder): List<Any> {
        return engine.sort(field, order)
    }
    
    /**
     * Limpia la ordenación.
     */
    fun clear() {
        state.clear()
        notifier.notifyCleared()
    }
    
    /**
     * Obtiene el campo de ordenación actual.
     */
    fun getSortField(): String? {
        return state.getField()
    }
    
    /**
     * Obtiene el orden actual.
     */
    fun getSortOrder(): SortOrder {
        return state.getOrder()
    }
    
    /**
     * Valida un campo de ordenación.
     */
    fun validate(field: String): Boolean {
        return validator.validate(field)
    }
}
```

### SortEngine

```kotlin
class SortEngine {
    
    fun sort(field: String, order: SortOrder): List<Any> {
        // Ordenar lista según campo y orden
        return emptyList()
    }
}
```

### SortState

```kotlin
class SortState {
    private var field: String? = null
    private var order: SortOrder = SortOrder.ASCENDING
    
    fun set(field: String, order: SortOrder) {
        this.field = field
        this.order = order
    }
    
    fun getField(): String? {
        return field
    }
    
    fun getOrder(): SortOrder {
        return order
    }
    
    fun clear() {
        field = null
        order = SortOrder.ASCENDING
    }
}

enum class SortOrder {
    ASCENDING,
    DESCENDING
}
```

### SortValidator

```kotlin
class SortValidator {
    
    fun validate(field: String): Boolean {
        // Validar campo de ordenación
        return true
    }
}
```

### SortNotifier

```kotlin
class SortNotifier {
    
    fun notifySorted(field: String, order: SortOrder) {
        // Notificar ordenación
    }
    
    fun notifyCleared() {
        // Notificar limpieza
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SortScreen(
    viewModel: SortViewModel = koinViewModel()
) {
    val sortField by viewModel.sortField.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    
    Column {
        // Selector de campo
        DropdownMenu(
            options = listOf("name", "date", "size"),
            selected = sortField,
            onSelected = { viewModel.sort(it, sortOrder) }
        )
        
        // Selector de orden
        Row {
            Button(
                onClick = { viewModel.sort(sortField ?: "name", SortOrder.ASCENDING) }
            ) {
                Text("Ascending")
            }
            
            Button(
                onClick = { viewModel.sort(sortField ?: "name", SortOrder.DESCENDING) }
            ) {
                Text("Descending")
            }
        }
        
        Button(
            onClick = { viewModel.clear() }
        ) {
            Text("Clear sort")
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class SortException(message: String) : Exception(message) {
    class InvalidField(message: String) : SortException(message)
    class SortFailed(message: String) : SortException(message)
    class ValidationFailed(message: String) : SortException(message)
}
```

## Rendimiento

### Objetivos

- **Ordenación:** < 10ms
- **Validación:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Ordenación incremental** — ordenar solo cambios
3. **Validación eficiente** — validación optimizada

## Seguridad

1. **Validación de campo** — campo válido
2. **Límite de tamaño** — campo < 100 caracteres
3. **Escape de HTML** — evitar XSS

## Próximos pasos

1. Implementar `MiniAppSort`
2. Implementar `SortEngine`
3. Implementar `SortState`
4. Implementar `SortValidator`
5. Implementar `SortNotifier`
6. Tests unitarios
