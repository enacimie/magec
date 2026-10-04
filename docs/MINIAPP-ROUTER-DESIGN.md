# Diseño: MiniAppRouter

## Visión general

El MiniAppRouter es el componente que gestiona la navegación dentro de las mini-apps. Mantiene un stack de navegación independiente para cada mini-app, permitiendo que las mini-apps tengan su propia jerarquía de pantallas.

## Responsabilidades

1. **Gestionar** el stack de navegación de cada mini-app
2. **Manejar** la navegación entre pantallas de mini-apps
3. **Mantener** el estado de navegación
4. **Integrar** con el NavGraph principal

## Arquitectura

```
MiniAppRouter
├── NavigationStack (stack de navegación)
├── NavigationHistory (historial de navegación)
└── NavigationState (estado de navegación)
```

## Flujo de navegación

```
1. MiniAppRouter.navigate(route)
   └── Añadir route al stack
   └── Actualizar estado
   └── Notificar a observadores
   
2. MiniAppRouter.back()
   └── Eliminar última route del stack
   └── Actualizar estado
   └── Notificar a observadores
   
3. MiniAppRouter.canGoBack()
   └── Verificar si el stack tiene más de una route
   └── Retornar Boolean
```

## Componentes

### MiniAppRouter

```kotlin
class MiniAppRouter {
    private val _backStack = MutableStateFlow<List<String>>(emptyList())
    val backStack: StateFlow<List<String>> = _backStack.asStateFlow()
    
    private val _currentRoute = MutableStateFlow<String?>(null)
    val currentRoute: StateFlow<String?> = _currentRoute.asStateFlow()
    
    /**
     * Navega a una ruta.
     */
    fun navigate(route: String) {
        val current = _backStack.value.toMutableList()
        current.add(route)
        _backStack.value = current
        _currentRoute.value = route
    }
    
    /**
     * Navega hacia atrás.
     */
    fun back(): Boolean {
        val current = _backStack.value.toMutableList()
        if (current.size <= 1) return false
        
        current.removeAt(current.size - 1)
        _backStack.value = current
        _currentRoute.value = current.lastOrNull()
        return true
    }
    
    /**
     * Verifica si puede navegar hacia atrás.
     */
    fun canGoBack(): Boolean {
        return _backStack.value.size > 1
    }
    
    /**
     * Obtiene la ruta actual.
     */
    fun getCurrentRoute(): String? {
        return _currentRoute.value
    }
    
    /**
     * Obtiene el stack de navegación.
     */
    fun getBackStack(): List<String> {
        return _backStack.value
    }
    
    /**
     * Limpia el stack de navegación.
     */
    fun clear() {
        _backStack.value = emptyList()
        _currentRoute.value = null
    }
    
    /**
     * Reemplaza la ruta actual.
     */
    fun replace(route: String) {
        _backStack.value = listOf(route)
        _currentRoute.value = route
    }
}
```

### NavigationStack

```kotlin
class NavigationStack {
    private val stack = mutableListOf<String>()
    
    fun push(route: String) {
        stack.add(route)
    }
    
    fun pop(): String? {
        if (stack.isEmpty()) return null
        return stack.removeAt(stack.size - 1)
    }
    
    fun peek(): String? {
        return stack.lastOrNull()
    }
    
    fun size(): Int {
        return stack.size
    }
    
    fun isEmpty(): Boolean {
        return stack.isEmpty()
    }
    
    fun clear() {
        stack.clear()
    }
    
    fun toList(): List<String> {
        return stack.toList()
    }
}
```

### NavigationHistory

```kotlin
class NavigationHistory {
    private val history = mutableListOf<String>()
    
    fun add(route: String) {
        history.add(route)
    }
    
    fun removeLast(): String? {
        if (history.isEmpty()) return null
        return history.removeAt(history.size - 1)
    }
    
    fun getLast(): String? {
        return history.lastOrNull()
    }
    
    fun clear() {
        history.clear()
    }
    
    fun toList(): List<String> {
        return history.toList()
    }
}
```

## Integración con NavGraph

```kotlin
@Composable
fun MagecNavGraph() {
    val navController = rememberNavController()
    
    // Plugin screens (fábrica)
    val pluginRegistry = KoinJavaComponent.getKoin().get<PluginRegistry>()
    val pluginScreens = pluginRegistry.activeScreens()
    
    // Mini-app screens (instaladas)
    val miniAppRegistry = KoinJavaComponent.getKoin().get<MiniAppRegistry>()
    val miniAppScreens = miniAppRegistry.getRoutes()
    
    NavHost(...) {
        // App screens
        composable("home") { HomeScreen(...) }
        
        // Plugin screens
        pluginScreens.forEach { screen ->
            composable(screen.route) { screen.composable(navController) }
        }
        
        // Mini-app screens
        miniAppScreens.forEach { screen ->
            composable(screen.route) { screen.composable(navController) }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class RouterException(message: String) : Exception(message) {
    class NavigationFailed(message: String) : RouterException(message)
    class RouteNotFound(message: String) : RouterException(message)
    class StackEmpty(message: String) : RouterException(message)
}
```

## Rendimiento

### Objetivos

- **Navegación:** < 10ms
- **Back:** < 5ms
- **Estado:** < 1ms

### Optimizaciones

1. **Caché de rutas** — rutas en memoria
2. **Lazy loading** — cargar solo cuando se necesita
3. **StateFlow** — estado reactivo eficiente

## Seguridad

1. **Validación de rutas** — rutas válidas
2. **Límite de stack** — máximo 100 rutas
3. **Sandbox** — las mini-apps no pueden acceder a código nativo

## Próximos pasos

1. Implementar `MiniAppRouter`
2. Implementar `NavigationStack`
3. Implementar `NavigationHistory`
4. Integrar con `NavGraph`
5. Tests unitarios
