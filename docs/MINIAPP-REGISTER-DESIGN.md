# Diseño: MiniAppRegister

## Visión general

El MiniAppRegister es el componente que gestiona las pantallas de registro de las mini-apps. Proporciona registro de usuarios con email/contraseña y validación de campos.

## Responsabilidades

1. **Renderizar** pantallas de registro definidas en YAML
2. **Registrar** nuevos usuarios
3. **Validar** campos de registro
4. **Manejar** errores de registro

## Arquitectura

```
MiniAppRegister
├── RegisterRenderer (renderizador de registro)
├── RegisterManager (gestor de registro)
├── ValidationManager (gestor de validación)
└── ErrorHandler (manejador de errores)
```

## Flujo de registro

```
1. MiniAppRegister.render(screen)
   └── RegisterRenderer.render(screen)
       └── Mostrar formulario
       └── Aplicar validaciones
       └── Retornar RegisterView
   
2. MiniAppRegister.register(data)
   └── RegisterManager.register(data)
       └── Validar datos
       └── Crear cuenta
       └── Retornar RegisterResult
```

## Componentes

### MiniAppRegister

```kotlin
class MiniAppRegister(
    private val renderer: RegisterRenderer,
    private val manager: RegisterManager,
    private val validator: ValidationManager,
    private val errorHandler: ErrorHandler
) {
    /**
     * Renderiza una pantalla de registro.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Registra un nuevo usuario.
     */
    suspend fun register(data: Map<String, String>): RegisterResult {
        return manager.register(data)
    }
    
    /**
     * Valida los datos de registro.
     */
    fun validate(data: Map<String, String>): ValidationResult {
        return validator.validate(data)
    }
}
```

### RegisterRenderer

```kotlin
class RegisterRenderer {
    
    @Composable
    fun Render(screen: Screen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = screen.label ?: "Register",
                style = MaterialTheme.typography.headlineMedium
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Campo de nombre
            OutlinedTextField(
                value = "",
                onValueChange = { },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Campo de email
            OutlinedTextField(
                value = "",
                onValueChange = { },
                label = { Text("Email") },
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Campo de contraseña
            OutlinedTextField(
                value = "",
                onValueChange = { },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Botón de registro
            Button(
                onClick = { },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Register")
            }
        }
    }
}
```

### RegisterManager

```kotlin
class RegisterManager(
    private val httpClient: HttpClient
) {
    suspend fun register(data: Map<String, String>): RegisterResult {
        return try {
            val response = httpClient.post<AuthResponse>(
                url = "$STORE_URL/auth/register",
                body = data
            )
            
            RegisterResult.Success(response.token, response.user)
        } catch (e: Exception) {
            RegisterResult.Error(e.message ?: "Registration failed")
        }
    }
}

sealed class RegisterResult {
    data class Success(val token: String, val user: User) : RegisterResult()
    data class Error(val message: String) : RegisterResult()
}
```

### ValidationManager

```kotlin
class ValidationManager {
    
    fun validate(data: Map<String, String>): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // Validar nombre
        if (data["name"].isNullOrBlank()) {
            errors.add(ValidationError("name", "Name is required"))
        }
        
        // Validar email
        if (data["email"].isNullOrBlank()) {
            errors.add(ValidationError("email", "Email is required"))
        } else if (!isValidEmail(data["email"]!!)) {
            errors.add(ValidationError("email", "Invalid email format"))
        }
        
        // Validar contraseña
        if (data["password"].isNullOrBlank()) {
            errors.add(ValidationError("password", "Password is required"))
        } else if (data["password"]!!.length < 8) {
            errors.add(ValidationError("password", "Password must be at least 8 characters"))
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
    
    private fun isValidEmail(email: String): Boolean {
        return email.matches(Regex("^[A-Za-z0-9+_.-]+@(.+)$"))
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

### ErrorHandler

```kotlin
class ErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("email_exists") -> "Email already registered"
            error.contains("weak_password") -> "Password is too weak"
            error.contains("network") -> "Network error. Please try again."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun RegisterScreen(
    viewModel: RegisterViewModel = koinViewModel()
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    
    Column {
        if (isLoading) {
            LoadingScreen()
        } else {
            MiniAppRegister.Render(screen)
        }
        
        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class RegisterException(message: String) : Exception(message) {
    class InvalidData(message: String) : RegisterException(message)
    class NetworkError(message: String) : RegisterException(message)
    class EmailExists(message: String) : RegisterException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Registro:** < 2s
- **Validación:** < 10ms

### Optimizaciones

1. **Validación en tiempo real** — validar mientras el usuario escribe
2. **Registro asíncrono** — no bloquear UI
3. **Manejo de errores** — mensajes claros

## Seguridad

1. **Validación de datos** — validar antes de enviar
2. **Contraseña segura** — mínimo 8 caracteres
3. **Almacenamiento seguro** — token en SharedPreferences cifrado
4. **Manejo de errores** — no revelar información sensible

## Próximos pasos

1. Implementar `MiniAppRegister`
2. Implementar `RegisterRenderer`
3. Implementar `RegisterManager`
4. Implementar `ValidationManager`
5. Implementar `ErrorHandler`
6. Tests unitarios
