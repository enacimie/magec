# Diseño: MiniAppScreen

## Visión general

El MiniAppScreen es el componente que renderiza las pantallas de mini-apps. Actúa como puente entre el NavGraph y el MiniAppInterpreter, cargando y mostrando pantallas definidas en YAML.

## Responsabilidades

1. **Cargar** pantallas YAML desde el sistema de archivos
2. **Renderizar** pantallas con Compose
3. **Gestionar** el estado de carga y error
4. **Manejar** la navegación dentro de la mini-app

## Arquitectura

```
MiniAppScreen
├── ScreenLoader (carga de pantallas)
├── ScreenRenderer (renderizado con Compose)
└── ErrorHandler (manejo de errores)
```

## Flujo de renderizado

```
1. MiniAppScreen(route, navController)
   └── Extraer miniAppId y screenId de route
   └── ScreenLoader.load(miniAppId, screenId)
       └── Leer /data/miniapps/{miniAppId}/screens/{screenId}.yaml
       └── ScreenParser.parse(yaml)
       └── Retornar Screen
   
2. ScreenRenderer.render(screen)
   └── cuando screen.type:
       └── LIST → ListScreen(screen)
       └── DETAIL → DetailScreen(screen)
       └── FORM → FormScreen(screen)
       └── DASHBOARD → DashboardScreen(screen)
       └── ...
```

## Componentes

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
    
    // Cargar pantalla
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
    
    // Renderizar
    when {
        isLoading -> LoadingScreen()
        error != null -> ErrorScreen(
            message = error!!,
            onRetry = { /* Reintentar */ }
        )
        screen != null -> interpreter.Render(screen!!)
    }
}

/**
 * Parsea una ruta de mini-app en (miniAppId, screenId).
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
                text = "Cargando...",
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
            Text("Reintentar")
        }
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
sealed class MiniAppException(message: String) : Exception(message) {
    class ScreenNotFound(message: String) : MiniAppException(message)
    class InvalidYaml(message: String) : MiniAppException(message)
    class UnsupportedScreenType(message: String) : MiniAppException(message)
    class EntityNotFound(message: String) : MiniAppException(message)
}
```

## Rendimiento

### Objetivos

- **Carga de pantalla:** < 100ms (con caché)
- **Renderizado:** < 16ms (60fps)
- **Memoria:** < 10MB por mini-app

### Optimizaciones

1. **Caché LRU** de pantallas interpretadas
2. **Lazy loading** de screenshots
3. **Debounce** en búsqueda
4. **Coroutines** para carga asíncrona

## Seguridad

1. **Validación de YAML** — esquema estricto
2. **Límite de tamaño** — archivos YAML < 1MB
3. **Sandbox** — las mini-apps no pueden acceder a código nativo
4. **Permisos** — declarados en manifest.json

## Próximos pasos

1. Implementar `MiniAppScreen`
2. Integrar con `NavGraph`
3. Tests unitarios
4. Tests de integración
