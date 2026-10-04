# Diseño: MiniAppInterpreter

## Visión general

El MiniAppInterpreter es el componente que lee archivos YAML de pantallas y los convierte en composables de Compose. Es el núcleo de las mini-apps: permite que pantallas definidas como datos se rendericen como UI nativa.

## Responsabilidades

1. **Leer** archivos YAML de pantallas desde el sistema de archivos
2. **Parsear** YAML a objetos `Screen`
3. **Renderizar** objetos `Screen` como composables de Compose
4. **Cachear** pantallas interpretadas para mejorar rendimiento
5. **Gestionar** entidades definidas en YAML

## Arquitectura

```
MiniAppInterpreter
├── ScreenParser (YAML → Screen)
├── ScreenRenderer (Screen → @Composable)
├── EntityParser (YAML → Entity)
├── ThemeParser (YAML → Theme)
└── ScreenCache (caché de pantallas)
```

## Flujo de interpretación

```
1. MiniAppInterpreter.load(miniAppId, screenId)
   └── Leer /data/miniapps/{miniAppId}/screens/{screenId}.yaml
   └── ScreenParser.parse(yaml)
   └── Retornar Screen
   
2. MiniAppInterpreter.render(screen)
   └── ScreenRenderer.render(screen)
       └── Compose: cuando screen.type:
           └── LIST → ListScreen(screen)
           └── DETAIL → DetailScreen(screen)
           └── FORM → FormScreen(screen)
           └── DASHBOARD → DashboardScreen(screen)
           └── SETTINGS → SettingsScreen(screen)
           └── LOGIN → LoginScreen(screen)
           └── REGISTER → RegisterScreen(screen)
           └── WEB → WebScreen(screen)
           └── WIZARD → WizardScreen(screen)
```

## Componentes

### MiniAppInterpreter

```kotlin
class MiniAppInterpreter(
    private val context: Context,
    private val screenParser: ScreenParser,
    private val screenRenderer: ScreenRenderer,
    private val screenCache: ScreenCache
) {
    /**
     * Carga una pantalla desde una mini-app.
     */
    suspend fun load(miniAppId: String, screenId: String): Screen {
        val cacheKey = "$miniAppId/$screenId"
        
        // Verificar caché
        screenCache.get(cacheKey)?.let { return it }
        
        // Leer archivo YAML
        val yamlFile = File(context.filesDir, "miniapps/$miniAppId/screens/$screenId.yaml")
        if (!yamlFile.exists()) {
            throw MiniAppException("Screen not found: $cacheKey")
        }
        
        // Parsear YAML
        val yaml = yamlFile.readText()
        val screen = screenParser.parse(yaml)
        
        // Guardar en caché
        screenCache.put(cacheKey, screen)
        
        return screen
    }
    
    /**
     * Renderiza una pantalla como composable.
     */
    @Composable
    fun Render(screen: Screen) {
        screenRenderer.render(screen)
    }
    
    /**
     * Obtiene las rutas de una mini-app.
     */
    fun getRoutes(miniAppId: String): List<String> {
        val screensDir = File(context.filesDir, "miniapps/$miniAppId/screens")
        if (!screensDir.exists()) return emptyList()
        
        return screensDir.listFiles()
            ?.filter { it.extension == "yaml" }
            ?.map { it.nameWithoutExtension }
            ?.map { "$miniAppId/$it" }
            ?: emptyList()
    }
    
    /**
     * Limpia la caché de una mini-app.
     */
    fun clearCache(miniAppId: String) {
        screenCache.clear(miniAppId)
    }
}
```

### ScreenParser

```kotlin
class ScreenParser {
    private val yaml = Yaml()
    
    fun parse(yamlString: String): Screen {
        val data = yaml.load<Map<String, Any>>(yamlString)
        
        return Screen(
            type = parseScreenType(data["type"] as? String),
            entity = data["entity"] as? String,
            label = data["label"] as? String,
            sort = data["sort"] as? String,
            search = parseSearch(data["search"]),
            filter = parseFilter(data["filter"]),
            summary = parseSummary(data["summary"]),
            items = parseItems(data["items"]),
            empty = parseEmpty(data["empty"]),
            fields = parseFields(data["fields"]),
            steps = parseSteps(data["steps"]),
            layout = parseLayout(data["layout"]),
            actions = parseActions(data["actions"]),
            onSave = parseActions(data["onSave"]),
            onDelete = parseActions(data["onDelete"]),
            sections = parseSections(data["sections"]),
            widgets = parseWidgets(data["widgets"])
        )
    }
    
    private fun parseScreenType(type: String?): ScreenType {
        return when (type) {
            "list" -> ScreenType.LIST
            "detail" -> ScreenType.DETAIL
            "form" -> ScreenType.FORM
            "login" -> ScreenType.LOGIN
            "register" -> ScreenType.REGISTER
            "settings" -> ScreenType.SETTINGS
            "dashboard" -> ScreenType.DASHBOARD
            "web" -> ScreenType.WEB
            "wizard" -> ScreenType.WIZARD
            else -> throw MiniAppException("Unknown screen type: $type")
        }
    }
    
    // ... más métodos de parseo
}
```

### ScreenRenderer

```kotlin
class ScreenRenderer {
    
    @Composable
    fun render(screen: Screen) {
        when (screen.type) {
            ScreenType.LIST -> ListScreen(screen)
            ScreenType.DETAIL -> DetailScreen(screen)
            ScreenType.FORM -> FormScreen(screen)
            ScreenType.LOGIN -> LoginScreen(screen)
            ScreenType.REGISTER -> RegisterScreen(screen)
            ScreenType.SETTINGS -> SettingsScreen(screen)
            ScreenType.DASHBOARD -> DashboardScreen(screen)
            ScreenType.WEB -> WebScreen(screen)
            ScreenType.WIZARD -> WizardScreen(screen)
        }
    }
    
    @Composable
    private fun ListScreen(screen: Screen) {
        // Implementación de pantalla de lista
        // Usa screen.items, screen.filter, screen.search, etc.
    }
    
    @Composable
    private fun DetailScreen(screen: Screen) {
        // Implementación de pantalla de detalle
    }
    
    @Composable
    private fun FormScreen(screen: Screen) {
        // Implementación de pantalla de formulario
    }
    
    // ... más implementaciones
}
```

### ScreenCache

```kotlin
class ScreenCache(
    private val maxSize: Int = 50
) {
    private val cache = LruCache<String, Screen>(maxSize)
    
    fun get(key: String): Screen? = cache.get(key)
    
    fun put(key: String, screen: Screen) {
        cache.put(key, screen)
    }
    
    fun clear(miniAppId: String) {
        // Eliminar todas las entradas que empiezan con miniAppId
        val keysToRemove = cache.snapshot().keys.filter { it.startsWith("$miniAppId/") }
        keysToRemove.forEach { cache.remove(it) }
    }
    
    fun clear() {
        cache.evictAll()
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
        miniAppScreens.forEach { route ->
            composable(route) { navController ->
                MiniAppScreen(route = route, navController = navController)
            }
        }
    }
}

@Composable
fun MiniAppScreen(route: String, navController: NavController) {
    val interpreter = remember { getMiniAppInterpreter() }
    val screen = remember(route) {
        // Cargar pantalla de forma asíncrona
        // ...
    }
    
    screen?.let {
        interpreter.Render(it)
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

## Caché

### Estrategia

1. **Pantallas interpretadas:** caché en memoria (LRU, 50 pantallas)
2. **Entidades:** caché en memoria (LRU, 20 entidades)
3. **Temas:** caché en memoria (LRU, 10 temas)
4. **Archivos YAML:** caché en disco (hasta desinstalar)

### Invalidación

- Al instalar: no invalidar (mini-app nueva)
- Al actualizar: invalidar caché de la mini-app
- Al desinstalar: invalidar caché de la mini-app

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

1. Implementar `MiniAppInterpreter`
2. Implementar `ScreenParser`
3. Implementar `ScreenRenderer`
4. Implementar `ScreenCache`
5. Tests unitarios
