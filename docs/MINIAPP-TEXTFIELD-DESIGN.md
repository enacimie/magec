# Diseño: MiniAppTextField

## Visión general

El MiniAppTextField es el componente que gestiona los campos de texto de las mini-apps. Proporciona campos de texto con validación, máscaras y estilos personalizados.

## Responsabilidades

1. **Renderizar** campos de texto definidos en YAML
2. **Validar** valores de campos
3. **Aplicar** máscaras de entrada
4. **Gestionar** estado de campos

## Arquitectura

```
MiniAppTextField
├── TextFieldRenderer (renderizador de campos)
├── TextFieldValidator (validador de campos)
├── InputMaskManager (gestor de máscaras)
└── TextFieldState (estado de campos)
```

## Flujo de campo de texto

```
1. MiniAppTextField.render(field)
   └── TextFieldRenderer.render(field)
       └── Aplicar máscara
       └── Aplicar validación
       └── Renderizar campo
       └── Retornar TextFieldView
   
2. MiniAppTextField.validate(value)
   └── TextFieldValidator.validate(value)
       └── Validar según reglas
       └── Retornar ValidationResult
   
3. MiniAppTextField.applyMask(value)
   └── InputMaskManager.apply(value)
       └── Aplicar máscara
       └── Retornar valor con máscara
```

## Componentes

### MiniAppTextField

```kotlin
class MiniAppTextField(
    private val renderer: TextFieldRenderer,
    private val validator: TextFieldValidator,
    private val maskManager: InputMaskManager,
    private val state: TextFieldState
) {
    /**
     * Renderiza un campo de texto.
     */
    @Composable
    fun Render(field: Field) {
        renderer.Render(field)
    }
    
    /**
     * Valida un valor.
     */
    fun validate(value: String): ValidationResult {
        return validator.validate(value)
    }
    
    /**
     * Aplica una máscara a un valor.
     */
    fun applyMask(value: String): String {
        return maskManager.apply(value)
    }
    
    /**
     * Establece el valor del campo.
     */
    fun setValue(value: String) {
        state.setValue(value)
    }
    
    /**
     * Obtiene el valor del campo.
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
                // Mostrar error de validación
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
        
        // Validar longitud mínima
        if (value.length < 3) {
            errors.add(ValidationError(
                field = "text",
                message = "Must be at least 3 characters"
            ))
        }
        
        // Validar longitud máxima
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
        // Aplicar máscara según tipo
        return value
    }
    
    fun applyPhoneMask(value: String): String {
        // Aplicar máscara de teléfono
        return value
    }
    
    fun applyDateMask(value: String): String {
        // Aplicar máscara de fecha
        return value
    }
    
    fun applyCurrencyMask(value: String): String {
        // Aplicar máscara de moneda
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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class TextFieldException(message: String) : Exception(message) {
    class InvalidValue(message: String) : TextFieldException(message)
    class ValidationFailed(message: String) : TextFieldException(message)
    class MaskFailed(message: String) : TextFieldException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Validación:** < 5ms
- **Máscara:** < 1ms

### Optimizaciones

1. **Caché de estado** — estado en memoria
2. **Validación incremental** — validar solo cambios
3. **Máscara eficiente** — máscara precalculada

## Seguridad

1. **Validación de valor** — valor válido
2. **Escape de HTML** — evitar XSS
3. **Límite de tamaño** — valor < 10KB

## Próximos pasos

1. Implementar `MiniAppTextField`
2. Implementar `TextFieldRenderer`
3. Implementar `TextFieldValidator`
4. Implementar `InputMaskManager`
5. Implementar `TextFieldState`
6. Tests unitarios
