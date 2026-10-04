# Diseño: MiniAppLogin

## Visión general

El MiniAppLogin es el componente que gestiona las pantallas de login de las mini-apps. Proporciona autenticación de usuarios con email/contraseña y proveedores sociales.

## Responsabilidades

1. **Renderizar** pantallas de login definidas en YAML
2. **Autenticar** usuarios
3. **Gestionar** sesiones de usuario
4. **Manejar** errores de autenticación

## Arquitectura

```
MiniAppLogin
├── LoginRenderer (renderizador de login)
├── AuthManager (gestor de autenticación)
├── SessionManager (gestor de sesiones)
└── ErrorHandler (manejador de errores)
```

## Flujo de login

```
1. MiniAppLogin.render(screen)
   └── LoginRenderer.render(screen)
       └── Mostrar formulario
       └── Aplicar validaciones
       └── Retornar LoginView
   
2. MiniAppLogin.login(email, password)
   └── AuthManager.login(email, password)
       └── Validar credenciales
       └── Crear sesión
       └── Retornar AuthResult
   
3. MiniAppLogin.logout()
   └── SessionManager.logout()
       └── Eliminar sesión
       └── Notificar logout
```

## Componentes

### MiniAppLogin

```kotlin
class MiniAppLogin(
    private val renderer: LoginRenderer,
    private val authManager: AuthManager,
    private val sessionManager: SessionManager,
    private val errorHandler: ErrorHandler
) {
    /**
     * Renderiza una pantalla de login.
     */
    @Composable
    fun Render(screen: Screen) {
        renderer.Render(screen)
    }
    
    /**
     * Inicia sesión.
     */
    suspend fun login(email: String, password: String): AuthResult {
        return authManager.login(email, password)
    }
    
    /**
     * Cierra sesión.
     */
    fun logout() {
        sessionManager.logout()
    }
    
    /**
     * Verifica si el usuario está autenticado.
     */
    fun isAuthenticated(): Boolean {
        return sessionManager.isAuthenticated()
    }
    
    /**
     * Obtiene el usuario actual.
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
            
            // Botón de login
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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class LoginException(message: String) : Exception(message) {
    class InvalidCredentials(message: String) : LoginException(message)
    class NetworkError(message: String) : LoginException(message)
    class SessionExpired(message: String) : LoginException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Autenticación:** < 2s
- **Cierre de sesión:** < 10ms

### Optimizaciones

1. **Caché de sesión** — sesión en memoria
2. **Autenticación asíncrona** — no bloquear UI
3. **Manejo de errores** — mensajes claros

## Seguridad

1. **Validación de credenciales** — validar antes de enviar
2. **Almacenamiento seguro** — token en SharedPreferences cifrado
3. **Expiración de sesión** — token con TTL
4. **Manejo de errores** — no revelar información sensible

## Próximos pasos

1. Implementar `MiniAppLogin`
2. Implementar `LoginRenderer`
3. Implementar `AuthManager`
4. Implementar `SessionManager`
5. Implementar `ErrorHandler`
6. Tests unitarios
