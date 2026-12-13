# Design: MiniAppRouter

## Overview

The MiniAppRouter component manages navigation inside mini-apps. It keeps an independent navigation stack per mini-app, letting mini-apps have their own screen hierarchy.

## Responsibilities

1. **Manage** the navigation each stack mini-app
2. **Handle** navigation between screens of mini-apps
3. **Maintain** the navigation state
4. **Integrate** with the main NavGraph

## Architecture

```
MiniAppRouter
├── NavigationStack (navigation stack)
├── NavigationHistory (navigation history)
└── NavigationState (navigation state)
```

## Navigation flow

```
1. MiniAppRouter.navigate(route)
   └── Add route on the stack
   └── Update state
   └── Notify to observadores
   
2. MiniAppRouter.back()
   └── Delete last stack route
   └── Update state
   └── Notify to observadores
   
3. MiniAppRouter.canGoBack()
   └── Check if the stack has a route more
   └── Return Boolean
```

## Components

### MiniAppRouter

```kotlin
class MiniAppRouter {
    private val _backStack = MutableStateFlow<List<String>>(emptyList())
    val backStack: StateFlow<List<String>> = _backStack.asStateFlow()
    
    private val _currentRoute = MutableStateFlow<String?>(null)
    val currentRoute: StateFlow<String?> = _currentRoute.asStateFlow()
    
    /**
     * Navega to a ruta.
     */
    fun navigate(route: String) {
        val current = _backStack.value.toMutableList()
        current.add(route)
        _backStack.value = current
        _currentRoute.value = route
    }
    
    /**
     * Navega back.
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
     * Checks if it can navigate back.
     */
    fun canGoBack(): Boolean {
        return _backStack.value.size > 1
    }
    
    /**
     * Returns the ruta current.
     */
    fun getCurrentRoute(): String? {
        return _currentRoute.value
    }
    
    /**
     * Returns the navigation stack.
     */
    fun getBackStack(): List<String> {
        return _backStack.value
    }
    
    /**
     * Clears the navigation stack.
     */
    fun clear() {
        _backStack.value = emptyList()
        _currentRoute.value = null
    }
    
    /**
     * Reemplaza the ruta current.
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

## NavGraph integration

```kotlin
@Composable
fun MagecNavGraph() {
    val navController = rememberNavController()
    
    // Plugin screens (factory)
    val pluginRegistry = KoinJavaComponent.getKoin().get<PluginRegistry>()
    val pluginScreens = pluginRegistry.activeScreens()
    
    // Mini-app screens (installed)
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

## Error handling

```kotlin
sealed class RouterException(message: String) : Exception(message) {
    class NavigationFailed(message: String) : RouterException(message)
    class RouteNotFound(message: String) : RouterException(message)
    class StackEmpty(message: String) : RouterException(message)
}
```

## Performance

### Objetivos

- **Navigation:** < 10ms
- **Back:** < 5ms
- **State:** < 1ms

### Optimizations

1. **Cache routes** - routes in memory
2. **lazy loading** - load only when to needs
3. **StateFlow** - state reactive efficient

## Security

1. **Validation routes** - routes valid
2. **stack limit** - maximum 100 routes
3. **Sandbox** - mini-apps cannot access native code

## Next steps

1. Implement `MiniAppRouter`
2. Implement `NavigationStack`
3. Implement `NavigationHistory`
4. Integrate with `NavGraph`
5. Tests unitarios
