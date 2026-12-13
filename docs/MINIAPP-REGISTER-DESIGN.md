# Design: MiniAppRegister

## Overview

The MiniAppRegister component manages mini-app register screens. It provides user sign-up with email/password and field validation.

## Responsibilities

1. **Render** record screens defined in YAML
2. **Record** new users
3. **Validate** record fields
4. **Handle** record errors

## Architecture

```
MiniAppRegister
├── RegisterRenderer (record renderer)
├── RegisterManager (record manager)
├── ValidationManager (validation manager)
└── ErrorHandler (error handler)
```

## record Flow

```
1. MiniAppRegister.render(screen)
   └── RegisterRenderer.render(screen)
       └── Show form
       └── Apply validaciones
       └── Return RegisterView
   
2. MiniAppRegister.register(data)
   └── RegisterManager.register(data)
       └── Validate data
       └── Create holds
       └── Return RegisterResult
```

## Components

### MiniAppRegister

```kotlin
class MiniAppRegister(
    private val renderer: RegisterRenderer,
    private val manager: RegisterManager,
    private val validator: ValidationManager,
    private val errorHandler: ErrorHandler
) {
    /**
     * Renders a record screen.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Records a new user.
     */
    suspend fun register(data: Map<String, String>): RegisterResult {
        return manager.register(data)
    }
    
    /**
     * Validates the record data.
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
            
            // nombre Field
            OutlinedTextField(
                value = "",
                onValueChange = { },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // email Field
            OutlinedTextField(
                value = "",
                onValueChange = { },
                label = { Text("Email") },
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // password Field
            OutlinedTextField(
                value = "",
                onValueChange = { },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // record Button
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
        
        // Validate nombre
        if (data["name"].isNullOrBlank()) {
            errors.add(ValidationError("name", "Name is required"))
        }
        
        // Validate email
        if (data["email"].isNullOrBlank()) {
            errors.add(ValidationError("email", "Email is required"))
        } else if (!isValidEmail(data["email"]!!)) {
            errors.add(ValidationError("email", "Invalid email format"))
        }
        
        // Validate password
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

## UI integration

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

## Error handling

```kotlin
sealed class RegisterException(message: String) : Exception(message) {
    class InvalidData(message: String) : RegisterException(message)
    class NetworkError(message: String) : RegisterException(message)
    class EmailExists(message: String) : RegisterException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Record:** < 2s
- **Validation:** < 10ms

### Optimizations

1. **Validation in real time** - validate while the user writes
2. **asynchronous record** - do not block the UI
3. **error handling** - messages claros

## Security

1. **Validation data** - validate send before
2. **safe password** - minimum 8 characters
3. **safe storage** - token in SharedPreferences encryption
4. **error handling** - do not reveal sensitive information

## Next steps

1. Implement `MiniAppRegister`
2. Implement `RegisterRenderer`
3. Implement `RegisterManager`
4. Implement `ValidationManager`
5. Implement `ErrorHandler`
6. Tests unitarios
