# Design: MiniAppTextField

## Overview

The MiniAppTextField manages the text fields for mini-apps. It provides text fields with validation, masks and styles custom.

## Responsibilities

1. **Render** text fields defined in YAML
2. **Validate** fields values
3. **Apply** entrada masks
4. **Manage** field state

## Architecture

```
MiniAppTextField
├── TextFieldRenderer (field renderer)
├── TextFieldValidator (field validator)
├── InputMaskManager (mask manager)
└── TextFieldState (field state)
```

## text Flow field

```
1. MiniAppTextField.render(field)
   └── TextFieldRenderer.render(field)
       └── Apply mask
       └── Apply validation
       └── Render field
       └── Return TextFieldView
   
2. MiniAppTextField.validate(value)
   └── TextFieldValidator.validate(value)
       └── Validate per rules
       └── Return ValidationResult
   
3. MiniAppTextField.applyMask(value)
   └── InputMaskManager.apply(value)
       └── Apply mask
       └── Return value with mask
```

## Components

### MiniAppTextField

```kotlin
class MiniAppTextField(
    private val renderer: TextFieldRenderer,
    private val validator: TextFieldValidator,
    private val maskManager: InputMaskManager,
    private val state: TextFieldState
) {
    /**
     * Renders a text field.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Validates a value.
     */
    fun validate(value: String): ValidationResult {
        return validator.validate(value)
    }
    
    /**
     * Applies a mask to a value.
     */
    fun applyMask(value: String): String {
        return maskManager.apply(value)
    }
    
    /**
     * Sets the field value.
     */
    fun setValue(value: String) {
        state.setValue(value)
    }
    
    /**
     * Returns the field value.
     */
    fun getValue(): String {
        return state.getValue()
    }
}
```

### TextFieldRenderer

```kotlin
class TextFieldRenderer {
    
    @Composable
    fun Render(field: Field) {
        when (field.type) {
            FieldType.TEXT -> TextField(field)
            FieldType.LONG_TEXT -> LongTextField(field)
            FieldType.EMAIL -> EmailTextField(field)
            FieldType.PHONE -> PhoneTextField(field)
            FieldType.URL -> UrlTextField(field)
            FieldType.PASSWORD -> PasswordTextField(field)
            FieldType.NUMBER -> NumberTextField(field)
            FieldType.DECIMAL -> DecimalTextField(field)
        }
    }
    
    @Composable
    private fun TextField(field: Field) {
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            isError = false,
            supportingText = {
                // Show validation error
            }
        )
    }
    
    @Composable
    private fun LongTextField(field: Field) {
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            maxLines = 5,
            minLines = 3
        )
    }
    
    @Composable
    private fun EmailTextField(field: Field) {
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
    }
    
    @Composable
    private fun PhoneTextField(field: Field) {
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )
    }
    
    @Composable
    private fun UrlTextField(field: Field) {
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
        )
    }
    
    @Composable
    private fun PasswordTextField(field: Field) {
        var passwordVisible by remember { mutableStateOf(false) }
        
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                    )
                }
            }
        )
    }
    
    @Composable
    private fun NumberTextField(field: Field) {
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
    }
    
    @Composable
    private fun DecimalTextField(field: Field) {
        OutlinedTextField(
            value = "",
            onValueChange = { },
            label = { Text(field.label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
}
```

### TextFieldValidator

```kotlin
class TextFieldValidator {
    
    fun validate(value: String): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // Validate length minimum
        if (value.length < 3) {
            errors.add(ValidationError(
                field = "text",
                message = "Must be at least 3 characters"
            ))
        }
        
        // Validate length maximum
        if (value.length > 1000) {
            errors.add(ValidationError(
                field = "text",
                message = "Must be at most 1000 characters"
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

### InputMaskManager

```kotlin
class InputMaskManager {
    
    fun apply(value: String): String {
        // Apply mask per type
        return value
    }
    
    fun applyPhoneMask(value: String): String {
        // Apply phone mask
        return value
    }
    
    fun applyDateMask(value: String): String {
        // Apply date mask
        return value
    }
    
    fun applyCurrencyMask(value: String): String {
        // Apply currency mask
        return value
    }
}
```

### TextFieldState

```kotlin
class TextFieldState {
    private var value = ""
    private var isFocused = false
    private var isError = false
    private var errorMessage: String? = null
    
    fun setValue(value: String) {
        this.value = value
    }
    
    fun getValue(): String {
        return value
    }
    
    fun setFocused(focused: Boolean) {
        isFocused = focused
    }
    
    fun isFocused(): Boolean {
        return isFocused
    }
    
    fun setError(error: Boolean, message: String? = null) {
        isError = error
        errorMessage = message
    }
    
    fun isError(): Boolean {
        return isError
    }
    
    fun getErrorMessage(): String? {
        return errorMessage
    }
}
```

## UI integration

```kotlin
@Composable
fun TextFieldScreen(
    viewModel: TextFieldViewModel = koinViewModel()
) {
    val fields by viewModel.fields.collectAsState()
    
    Column {
        fields.forEach { field ->
            MiniAppTextField.Render(field)
        }
    }
}
```

## Error handling

```kotlin
sealed class TextFieldException(message: String) : Exception(message) {
    class InvalidValue(message: String) : TextFieldException(message)
    class ValidationFailed(message: String) : TextFieldException(message)
    class MaskFailed(message: String) : TextFieldException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Validation:** < 5ms
- **Mask:** < 1ms

### Optimizations

1. **state cache** - state in memory
2. **incremental validation** - validate only changes
3. **efficient mask** - mask precalculada

## Security

1. **value validation** - value valid
2. **HTML escape** - avoid XSS
3. **size limit** - value < 10KB

## Next steps

1. Implement `MiniAppTextField`
2. Implement `TextFieldRenderer`
3. Implement `TextFieldValidator`
4. Implement `InputMaskManager`
5. Implement `TextFieldState`
6. Tests unitarios
