# Design: MiniAppScreen

## Overview

The MiniAppScreen component renders mini-app screens. It acts as a bridge between the NavGraph and the MiniAppInterpreter, loading and showing screens defined in YAML.

## Responsibilities

1. **Load** screens YAML from the files sistema
2. **Render** screens with Compose
3. **Manage** the loading state and error
4. **Handle** navigation inside the mini-app

## Architecture

```
MiniAppScreen
├── ScreenLoader (loads screens)
├── ScreenRenderer (rendered with Compose)
└── ErrorHandler (error handling)
```

## Render flow

```
1. MiniAppScreen(route, navController)
   └── Extraer miniAppId and route screenId
   └── ScreenLoader.load(miniAppId, screenId)
       └── Read /data/miniapps/{miniAppId}/screens/{screenId}.yaml
       └── ScreenParser.parse(yaml)
       └── Return Screen
   
2. ScreenRenderer.render(screen)
   └── when screen.type:
       └── LIST → ListScreen(screen)
       └── DETAIL → DetailScreen(screen)
       └── FORM → FormScreen(screen)
       └── DASHBOARD → DashboardScreen(screen)
       └── ...
```

## Components

### MiniAppScreen

```kotlin
@Composable
fun MiniAppScreen(
    route: String,
    navController: NavController
) {
    val interpreter = remember { getMiniAppInterpreter() }
    val scope = rememberCoroutineScope()
    
    var screen by remember { mutableStateOf<Screen?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    
    // Load screen
    LaunchedEffect(route) {
        isLoading = true
        error = null
        
        try {
            val (miniAppId, screenId) = parseRoute(route)
            screen = interpreter.load(miniAppId, screenId)
        } catch (e: Exception) {
            error = e.message ?: "Error loading screen"
        } finally {
            isLoading = false
        }
    }
    
    // Render
    when {
        isLoading -> LoadingScreen()
        error != null -> ErrorScreen(
            message = error!!,
            onRetry = { /* Retry */ }
        )
        screen != null -> interpreter.Render(screen!!)
    }
}

/**
 * Parse a ruta mini-app in (miniAppId, screenId).
 */
private fun parseRoute(route: String): Pair<String, String> {
    val parts = route.split("/")
    require(parts.size >= 2) { "Invalid route: $route" }
    return parts[0] to parts[1]
}
```

### LoadingScreen

```kotlin
@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Loading...",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
```

### ErrorScreen

```kotlin
@Composable
private fun ErrorScreen(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Error",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text("Retry")
        }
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
sealed class MiniAppException(message: String) : Exception(message) {
    class ScreenNotFound(message: String) : MiniAppException(message)
    class InvalidYaml(message: String) : MiniAppException(message)
    class UnsupportedScreenType(message: String) : MiniAppException(message)
    class EntityNotFound(message: String) : MiniAppException(message)
}
```

## Performance

### Objetivos

- **screen loads:** < 100ms (with cache)
- **Rendered:** < 16ms (60fps)
- **Memory:** < 10MB per mini-app

### Optimizations

1. **Cache LRU** of screens interpretadas
2. **lazy loading** of screenshots
3. **Debounce** on search
4. **Coroutines** for loads asynchronous

## Security

1. **YAML validation** - schema strict
2. **size limit** - files YAML < 1MB
3. **Sandbox** - mini-apps cannot access native code
4. **Permissions** - declarados in manifest.json

## Next steps

1. Implement `MiniAppScreen`
2. Integrate with `NavGraph`
3. Tests unitarios
4. Integration tests
