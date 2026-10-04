# Diseño: MiniAppForm

## Visión general

El MiniAppForm es el componente que gestiona los formularios de las mini-apps. Proporciona validación, estado y envío de formularios definidos en YAML.

## Responsabilidades

1. **Renderizar** formularios definidos en YAML
2. **Validar** campos de formulario
3. **Gestionar** el estado del formulario
4. **Enviar** datos del formulario

## Arquitectura

```
MiniAppForm
├── FormRenderer (renderizador de formularios)
├── FormValidator (validador de formularios)
├── FormState (estado del formulario)
└── FormSubmitter (enviador de formularios)
```

## Flujo de formulario

```
1. MiniAppForm.render(screen)
   └── FormRenderer.render(screen)
       └── Crear campos según screen.fields
       └── Aplicar validaciones
       └── Retornar FormState
   
2. MiniAppForm.validate(formState)
   └── FormValidator.validate(formState)
       └── Validar cada campo
       └── Retornar ValidationResult
   
3. MiniAppForm.submit(formState)
   └── FormSubmitter.submit(formState)
       └── Validar formulario
       └── Enviar datos
       └── Retornar SubmitResult
```

## Componentes

### MiniAppForm

```kotlin
class MiniAppForm(
    private val renderer: FormRenderer,
    private val validator: FormValidator,
    private val state: FormState,
    private val submitter: FormSubmitter
) {
    /**
     * Renderiza un formulario.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen, state)
    }
    
    /**
     * Valida el formulario.
     */
    fun validate(): ValidationResult {
        return validator.validate(state)
    }
    
    /**
     * Envía el formulario.
     */
    suspend fun submit(): SubmitResult {
        return submitter.submit(state)
    }
    
    /**
     * Obtiene el estado del formulario.
     */
    fun getState(): FormState {
        return state
    }
    
    /**
     * Establece un valor en el formulario.
     */
    fun setValue(field: String, value: Any?) {
        state.setValue(field, value)
    }
    
    /**
     * Obtiene un valor del formulario.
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
            
            // Validar campos requeridos
            if (field.required && value == null) {
                errors.add(ValidationError(
                    field = field.name,
                    message = "${field.label} is required"
                ))
            }
            
            // Validar longitud mínima
            if (value is String && value.length < (field.minLength ?: 0)) {
                errors.add(ValidationError(
                    field = field.name,
                    message = "${field.label} must be at least ${field.minLength} characters"
                ))
            }
            
            // Validar longitud máxima
            if (value is String && value.length > (field.maxLength ?: Int.MAX_VALUE)) {
                errors.add(ValidationError(
                    field = field.name,
                    message = "${field.label} must be at most ${field.maxLength} characters"
                ))
            }
            
            // Validar valores de enum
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

## Integración con UI

```kotlin
@Composable
fun FormScreen(
    viewModel: FormViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val validationResult by viewModel.validationResult.collectAsState()
    
    Column {
        // Renderizar formulario
        MiniAppForm.Render(screen)
        
        // Mostrar errores
        validationResult.errors.forEach { error ->
            Text(
                text = error.message,
                color = MaterialTheme.colorScheme.error
            )
        }
        
        // Botón de envío
        Button(
            onClick = { viewModel.submit() },
            enabled = validationResult.isValid
        ) {
            Text("Submit")
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class FormException(message: String) : Exception(message) {
    class ValidationFailed(message: String) : FormException(message)
    class SubmitFailed(message: String) : FormException(message)
    class InvalidField(message: String) : FormException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Validación:** < 10ms
- **Envío:** < 2s

### Optimizaciones

1. **Validación incremental** — validar solo campos modificados
2. **Caché de estado** — estado en memoria
3. **Envío asíncrono** — no bloquear UI

## Seguridad

1. **Validación de datos** — validar antes de enviar
2. **Escape de HTML** — evitar XSS
3. **Límite de tamaño** — datos < 1MB

## Próximos pasos

1. Implementar `MiniAppForm`
2. Implementar `FormRenderer`
3. Implementar `FormValidator`
4. Implementar `FormState`
5. Implementar `FormSubmitter`
6. Tests unitarios
