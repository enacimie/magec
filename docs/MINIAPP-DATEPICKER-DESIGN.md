# Diseño: MiniAppDatePicker

## Visión general

El MiniAppDatePicker es el componente que gestiona los selectores de fecha de las mini-apps. Proporciona selección de fechas con diferentes modos y formatos.

## Responsabilidades

1. **Renderizar** selectores de fecha definidos en YAML
2. **Gestionar** selección de fechas
3. **Validar** fechas seleccionadas
4. **Formatear** fechas según locale

## Arquitectura

```
MiniAppDatePicker
├── DatePickerRenderer (renderizador de selectores)
├── DatePickerState (estado de selector)
├── DateValidator (validador de fechas)
└── DateFormatter (formateador de fechas)
```

## Flujo de selector de fecha

```
1. MiniAppDatePicker.render(field)
   └── DatePickerRenderer.render(field)
       └── Mostrar selector
       └── Aplicar formato
       └── Retornar DatePickerView
   
2. MiniAppDatePicker.select(date)
   └── DatePickerState.select(date)
       └── Establecer fecha
       └── Notificar cambio
   
3. MiniAppDatePicker.validate()
   └── DateValidator.validate()
       └── Validar fecha
       └── Retornar ValidationResult
```

## Componentes

### MiniAppDatePicker

```kotlin
class MiniAppDatePicker(
    private val renderer: DatePickerRenderer,
    private val state: DatePickerState,
    private val validator: DateValidator,
    private val formatter: DateFormatter
) {
    /**
     * Renderiza un selector de fecha.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Selecciona una fecha.
     */
    fun select(date: LocalDate) {
        state.select(date)
    }
    
    /**
     * Obtiene la fecha seleccionada.
     */
    fun getSelected(): LocalDate? {
        return state.getSelected()
    }
    
    /**
     * Valida la fecha seleccionada.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
    
    /**
     * Formatea la fecha seleccionada.
     */
    fun format(): String {
        return formatter.format(state.getSelected())
    }
}
```

### DatePickerRenderer

```kotlin
class DatePickerRenderer {
    
    @Composable
    fun Render(field: Field) {
        when (field.type) {
            FieldType.DATE -> DatePicker(field)
            FieldType.DATETIME -> DateTimePicker(field)
            FieldType.TIME -> TimePicker(field)
        }
    }
    
    @Composable
    private fun DatePicker(field: Field) {
        val datePickerState = rememberDatePickerState()
        
        DatePicker(
            state = datePickerState,
            title = { Text(field.label) }
        )
    }
    
    @Composable
    private fun DateTimePicker(field: Field) {
        // Implementación de selector de fecha y hora
    }
    
    @Composable
    private fun TimePicker(field: Field) {
        val timePickerState = rememberTimePickerState()
        
        TimePicker(
            state = timePickerState,
            title = { Text(field.label) }
        )
    }
}
```

### DatePickerState

```kotlin
class DatePickerState {
    private var selectedDate: LocalDate? = null
    private var selectedTime: LocalTime? = null
    
    fun select(date: LocalDate) {
        selectedDate = date
    }
    
    fun select(time: LocalTime) {
        selectedTime = time
    }
    
    fun getSelected(): LocalDate? {
        return selectedDate
    }
    
    fun getSelectedTime(): LocalTime? {
        return selectedTime
    }
    
    fun clear() {
        selectedDate = null
        selectedTime = null
    }
}
```

### DateValidator

```kotlin
class DateValidator {
    
    fun validate(state: DatePickerState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        val selectedDate = state.getSelected()
        if (selectedDate == null) {
            errors.add(ValidationError(
                field = "date",
                message = "Date is required"
            ))
        } else {
            // Validar fecha mínima
            if (selectedDate.isBefore(LocalDate.now())) {
                errors.add(ValidationError(
                    field = "date",
                    message = "Date must be in the future"
                ))
            }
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

### DateFormatter

```kotlin
class DateFormatter {
    
    fun format(date: LocalDate?): String {
        return date?.format(DateTimeFormatter.ISO_DATE) ?: ""
    }
    
    fun format(date: LocalDate?, pattern: String): String {
        return date?.format(DateTimeFormatter.ofPattern(pattern)) ?: ""
    }
    
    fun formatTime(time: LocalTime?): String {
        return time?.format(DateTimeFormatter.ISO_TIME) ?: ""
    }
}
```

## Integración con UI

```kotlin
@Composable
fun DatePickerScreen(
    viewModel: DatePickerViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppDatePicker.Render(field)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class DatePickerException(message: String) : Exception(message) {
    class InvalidDate(message: String) : DatePickerException(message)
    class ValidationFailed(message: String) : DatePickerException(message)
    class FormatFailed(message: String) : DatePickerException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Validación:** < 5ms
- **Formateo:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Validación incremental** — validar solo cambios
3. **Formateo eficiente** — formateo precalculado

## Seguridad

1. **Validación de fecha** — fecha válida
2. **Formato correcto** — formato válido
3. **Locale correcto** — locale válido

## Próximos pasos

1. Implementar `MiniAppDatePicker`
2. Implementar `DatePickerRenderer`
3. Implementar `DatePickerState`
4. Implementar `DateValidator`
5. Implementar `DateFormatter`
6. Tests unitarios
