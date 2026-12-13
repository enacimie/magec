# Design: MiniAppLogin

## Overview

The MiniAppLogin component manages mini-app login screens. It provides user authentication with email/password and social providers.

## Responsibilities

1. **Render** login screens defined in YAML
2. **Authenticate** users
3. **Manage** user sessions
4. **Handle** authentication errors

## Architecture

```
MiniAppLogin
├── LoginRenderer (login renderer)
├── AuthManager (authentication manager)
├── SessionManager (session manager)
└── ErrorHandler (error handler)
```

## login Flow

```
1. MiniAppLogin.render(screen)
   └── LoginRenderer.render(screen)
       └── Show form
       └── Apply validaciones
       └── Return LoginView
   
2. MiniAppLogin.login(email, password)
   └── AuthManager.login(email, password)
       └── Validate credenciales
       └── Create session
       └── Return AuthResult
   
3. MiniAppLogin.logout()
   └── SessionManager.logout()
       └── Delete session
       └── Notify logout
```

## Components

### MiniAppLogin

```kotlin
class MiniAppLogin(
    private val renderer: LoginRenderer,
    private val authManager: AuthManager,
    private val sessionManager: SessionManager,
    private val errorHandler: ErrorHandler
) {
    /**
     * Renders a login screen.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Starts session.
     */
    suspend fun login(email: String, password: String): AuthResult {
        return authManager.login(email, password)
    }
    
    /**
     * Closes session.
     */
    fun logout() {
        sessionManager.logout()
    }
    
    /**
     * Checks if the user is autenticado.
     */
    fun isAuthenticated(): Boolean {
        return sessionManager.isAuthenticated()
    }
    
    /**
     * Returns the user current.
     */
    fun getCurrentUser(): User? {
        return sessionManager.getCurrentUser()
    }
}
```

### LoginRenderer

```kotlin
class LoginRenderer {
    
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
                text = screen.label ?: "Login",
                style = MaterialTheme.typography.headlineMedium
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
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
            
            // login Button
            Button(
                onClick = { },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Login")
            }
        }
    }
}
```

### AuthManager

```kotlin
class AuthManager(
    private val httpClient: HttpClient
) {
    suspend fun login(email: String, password: String): AuthResult {
        return try {
            val response = httpClient.post<AuthResponse>(
                url = "$STORE_URL/auth/login",
                body = mapOf("email" to email, "password" to password)
            )
            
            AuthResult.Success(response.token, response.user)
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "Login failed")
        }
    }
}

sealed class AuthResult {
    data class Success(val token: String, val user: User) : AuthResult()
    data class Error(val message: String) : AuthResult()
}
```

### SessionManager

```kotlin
class SessionManager(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_session", Context.MODE_PRIVATE)
    
    fun isAuthenticated(): Boolean {
        return prefs.getString("token", null) != null
    }
    
    fun getCurrentUser(): User? {
        val json = prefs.getString("user", null) ?: return null
        return gson.fromJson(json, User::class.java)
    }
    
    fun logout() {
        prefs.edit().clear().apply()
    }
}
```

### ErrorHandler

```kotlin
class ErrorHandler {
    
    fun handle(error: String): String {
        return when {
            error.contains("invalid_credentials") -> "Invalid email or password"
            error.contains("network") -> "Network error. Please try again."
            else -> "An error occurred. Please try again."
        }
    }
}
```

## UI integration

```kotlin
@Composable
fun LoginScreen(
    viewModel: LoginViewModel = koinViewModel()
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    
    Column {
        if (isLoading) {
            LoadingScreen()
        } else {
            MiniAppLogin.Render(screen)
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
sealed class LoginException(message: String) : Exception(message) {
    class InvalidCredentials(message: String) : LoginException(message)
    class NetworkError(message: String) : LoginException(message)
    class SessionExpired(message: String) : LoginException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **Authentication:** < 2s
- **Session close:** < 10ms

### Optimizations

1. **Cache session** - session in memory
2. **asynchronous authentication** - do not block the UI
3. **error handling** - messages claros

## Security

1. **credenciales validation** - validate send before
2. **safe storage** - token in SharedPreferences encryption
3. **Session expiry** - token with TTL
4. **error handling** - do not reveal sensitive information

## Next steps

1. Implement `MiniAppLogin`
2. Implement `LoginRenderer`
3. Implement `AuthManager`
4. Implement `SessionManager`
5. Implement `ErrorHandler`
6. Tests unitarios
