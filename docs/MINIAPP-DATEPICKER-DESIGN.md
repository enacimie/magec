# Design: MiniAppDatePicker

## Overview

The MiniAppDatePicker manages the date pickers for mini-apps. It provides dates selection with different modes and formats.

## Responsibilities

1. **Render** date pickers defined in YAML
2. **Manage** dates selection
3. **Validate** dates selected
4. **Format** dates per locale

## Architecture

```
MiniAppDatePicker
├── DatePickerRenderer (picker renderer)
├── DatePickerState (multi state-select picker)
├── DateValidator (date validator)
└── DateFormatter (dates formateador)
```

## multi Flow-select date picker

```
1. MiniAppDatePicker.render(field)
   └── DatePickerRenderer.render(field)
       └── Show multi-select picker
       └── Apply format
       └── Return DatePickerView
   
2. MiniAppDatePicker.select(date)
   └── DatePickerState.select(date)
       └── Set date
       └── Notify change
   
3. MiniAppDatePicker.validate()
   └── DateValidator.validate()
       └── Validate date
       └── Return ValidationResult
```

## Components

### MiniAppDatePicker

```kotlin
class MiniAppDatePicker(
    private val renderer: DatePickerRenderer,
    private val state: DatePickerState,
    private val validator: DateValidator,
    private val formatter: DateFormatter
) {
    /**
     * Renders a multi-select date picker.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Selects a date.
     */
    fun select(date: LocalDate) {
        state.select(date)
    }
    
    /**
     * Returns the date selected.
     */
    fun getSelected(): LocalDate? {
        return state.getSelected()
    }
    
    /**
     * Validates the date selected.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
    
    /**
     * Formatea the date selected.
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
        // Date and time picker implementation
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
            // Validate date minimum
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

## UI integration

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

## Error handling

```kotlin
sealed class DatePickerException(message: String) : Exception(message) {
    class InvalidDate(message: String) : DatePickerException(message)
    class ValidationFailed(message: String) : DatePickerException(message)
    class FormatFailed(message: String) : DatePickerException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Validation:** < 5ms
- **Formateo:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **incremental validation** - validate only changes
3. **efficient formateo** - formateo precalculado

## Security

1. **date validation** - date valid
2. **Format correct** - format valid
3. **Locale correct** - locale valid

## Next steps

1. Implement `MiniAppDatePicker`
2. Implement `DatePickerRenderer`
3. Implement `DatePickerState`
4. Implement `DateValidator`
5. Implement `DateFormatter`
6. Tests unitarios
