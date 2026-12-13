# Design: MiniAppForm

## Overview

The MiniAppForm manages the forms for mini-apps. It provides validation, state and forms send defined in YAML.

## Responsibilities

1. **Render** forms defined in YAML
2. **Validate** form fields
3. **Manage** the form state
4. **Send** form data

## Architecture

```
MiniAppForm
├── FormRenderer (form renderer)
├── FormValidator (form validator)
├── FormState (form state)
└── FormSubmitter (forms enviador)
```

## form Flow

```
1. MiniAppForm.render(screen)
   └── FormRenderer.render(screen)
       └── Create fields per screen.fields
       └── Apply validaciones
       └── Return FormState
   
2. MiniAppForm.validate(formState)
   └── FormValidator.validate(formState)
       └── Validate each field
       └── Return ValidationResult
   
3. MiniAppForm.submit(formState)
   └── FormSubmitter.submit(formState)
       └── Validate form
       └── Send data
       └── Return SubmitResult
```

## Components

### MiniAppForm

```kotlin
class MiniAppForm(
    private val renderer: FormRenderer,
    private val validator: FormValidator,
    private val state: FormState,
    private val submitter: FormSubmitter
) {
    /**
     * Renders a form.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen, state)
    }
    
    /**
     * Validates the form.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
    
    /**
     * Sends the form.
     */
    suspend fun submit(): SubmitResult {
        return submitter.submit(state)
    }
    
    /**
     * Returns the form state.
     */
    fun getState(): FormState {
        return state
    }
    
    /**
     * Sets a value in the form.
     */
    fun setValue(field: String, value: Any?) {
        state.setValue(field, value)
    }
    
    /**
     * Returns a form value.
     */
    fun getValue(field: String): Any? {
        return state.getValue(field)
    }
}
```

### FormRenderer

```kotlin
class FormRenderer {
    
    @Composable
    fun Render(screen: Screen, state: FormState) {
        Column {
            screen.fields.forEach { field ->
                when (field.type) {
                    FieldType.TEXT -> TextField(
                        value = state.getValue(field.name) as? String ?: "",
                        onValueChange = { state.setValue(field.name, it) },
                        label = { Text(field.label) }
                    )
                    FieldType.LONG_TEXT -> TextField(
                        value = state.getValue(field.name) as? String ?: "",
                        onValueChange = { state.setValue(field.name, it) },
                        label = { Text(field.label) },
                        maxLines = 5
                    )
                    FieldType.INT -> TextField(
                        value = state.getValue(field.name)?.toString() ?: "",
                        onValueChange = { state.setValue(field.name, it.toIntOrNull()) },
                        label = { Text(field.label) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    FieldType.DECIMAL -> TextField(
                        value = state.getValue(field.name)?.toString() ?: "",
                        onValueChange = { state.setValue(field.name, it.toDoubleOrNull()) },
                        label = { Text(field.label) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    FieldType.BOOLEAN -> Switch(
                        checked = state.getValue(field.name) as? Boolean ?: false,
                        onCheckedChange = { state.setValue(field.name, it) }
                    )
                    FieldType.ENUM -> DropdownMenu(
                        options = field.values ?: emptyList(),
                        selected = state.getValue(field.name) as? String,
                        onSelected = { state.setValue(field.name, it) }
                    )
                    FieldType.DATE -> DatePicker(
                        selected = state.getValue(field.name) as? LocalDate,
                        onSelected = { state.setValue(field.name, it) }
                    )
                    FieldType.DATETIME -> DateTimePicker(
                        selected = state.getValue(field.name) as? LocalDateTime,
                        onSelected = { state.setValue(field.name, it) }
                    )
                    FieldType.RELATION -> RelationDropdown(
                        relationTo = field.relationTo ?: "",
                        selected = state.getValue(field.name) as? String,
                        onSelected = { state.setValue(field.name, it) }
                    )
                    else -> TextField(
                        value = state.getValue(field.name)?.toString() ?: "",
                        onValueChange = { state.setValue(field.name, it) },
                        label = { Text(field.label) }
                    )
                }
            }
        }
    }
}
```

### FormValidator

```kotlin
class FormValidator {
    
    fun validate(state: FormState): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        state.getFields().forEach { field ->
            val value = state.getValue(field.name)
            
            // Validate fields requeridos
            if (field.required && value == null) {
                errors.add(ValidationError(
                    field = field.name,
                    message = "${field.label} is required"
                ))
            }
            
            // Validate length minimum
            if (value is String && value.length < (field.minLength ?: 0)) {
                errors.add(ValidationError(
                    field = field.name,
                    message = "${field.label} must be at least ${field.minLength} characters"
                ))
            }
            
            // Validate length maximum
            if (value is String && value.length > (field.maxLength ?: Int.MAX_VALUE)) {
                errors.add(ValidationError(
                    field = field.name,
                    message = "${field.label} must be at most ${field.maxLength} characters"
                ))
            }
            
            // Validate enum values
            if (field.type == FieldType.ENUM && value != null) {
                if (value !in (field.values ?: emptyList())) {
                    errors.add(ValidationError(
                        field = field.name,
                        message = "${field.label} must be one of: ${field.values?.joinToString()}"
                    ))
                }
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

### FormState

```kotlin
class FormState {
    private val values = mutableMapOf<String, Any?>()
    private val fields = mutableMapOf<String, Field>()
    
    fun setValue(field: String, value: Any?) {
        values[field] = value
    }
    
    fun getValue(field: String): Any? {
        return values[field]
    }
    
    fun setFields(fields: Map<String, Field>) {
        this.fields.clear()
        this.fields.putAll(fields)
    }
    
    fun getFields(): Map<String, Field> {
        return fields
    }
    
    fun clear() {
        values.clear()
        fields.clear()
    }
}
```

### FormSubmitter

```kotlin
class FormSubmitter(
    private val httpClient: HttpClient
) {
    suspend fun submit(state: FormState): SubmitResult {
        val data = state.getFields().keys.associateWith { state.getValue(it) }
        
        return try {
            httpClient.post(
                url = "$STORE_URL/submit",
                body = data
            )
            SubmitResult.Success
        } catch (e: Exception) {
            SubmitResult.Error(e.message ?: "Submit failed")
        }
    }
}

sealed class SubmitResult {
    object Success : SubmitResult()
    data class Error(val message: String) : SubmitResult()
}
```

## UI integration

```kotlin
@Composable
fun FormScreen(
    viewModel: FormViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val validationResult by viewModel.validationResult.collectAsState()
    
    Column {
        // Render form
        MiniAppForm.Render(screen)
        
        // Show errors
        validationResult.errors.forEach { error ->
            Text(
                text = error.message,
                color = MaterialTheme.colorScheme.error
            )
        }
        
        // send Button
        Button(
            onClick = { viewModel.submit() },
            enabled = validationResult.isValid
        ) {
            Text("Submit")
        }
    }
}
```

## Error handling

```kotlin
sealed class FormException(message: String) : Exception(message) {
    class ValidationFailed(message: String) : FormException(message)
    class SubmitFailed(message: String) : FormException(message)
    class InvalidField(message: String) : FormException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Validation:** < 10ms
- **Send:** < 2s

### Optimizations

1. **incremental validation** - validate only fields modificados
2. **state cache** - state in memory
3. **asynchronous send** - do not block the UI

## Security

1. **Validation data** - validate send before
2. **HTML escape** - avoid XSS
3. **size limit** - data < 1MB

## Next steps

1. Implement `MiniAppForm`
2. Implement `FormRenderer`
3. Implement `FormValidator`
4. Implement `FormState`
5. Implement `FormSubmitter`
6. Tests unitarios
