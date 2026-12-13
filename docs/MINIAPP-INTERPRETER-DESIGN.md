# Design: MiniAppInterpreter

## Overview

The MiniAppInterpreter component reads screen YAML files and turns them into Compose composables. It is the core of mini-apps: it lets screens defined as data render as native UI.

## Responsibilities

1. **Read** files YAML screens from the files sistema
2. **Parse** YAML to objetos `Screen`
3. **Render** objetos `Screen` as Compose composables
4. **Cache** interpreted screens for better performance
5. **Manage** entities defined in YAML

## Architecture

```
MiniAppInterpreter
├── ScreenParser (YAML → Screen)
├── ScreenRenderer (Screen → @Composable)
├── EntityParser (YAML → Entity)
├── ThemeParser (YAML → Theme)
└── ScreenCache (cache screens)
```

## interpretation Flow

```
1. MiniAppInterpreter.load(miniAppId, screenId)
   └── Read /data/miniapps/{miniAppId}/screens/{screenId}.yaml
   └── ScreenParser.parse(yaml)
   └── Return Screen
   
2. MiniAppInterpreter.render(screen)
   └── ScreenRenderer.render(screen)
       └── Compose: when screen.type:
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

## Components

### MiniAppInterpreter

```kotlin
class MiniAppInterpreter(
    private val context: Context,
    private val screenParser: ScreenParser,
    private val screenRenderer: ScreenRenderer,
    private val screenCache: ScreenCache
) {
    /**
     * Loads a screen from a mini-app.
     */
    suspend fun load(miniAppId: String, screenId: String): Screen {
        val cacheKey = "$miniAppId/$screenId"
        
        // Check cache
        screenCache.get(cacheKey)?.let { return it }
        
        // Read file YAML
        val yamlFile = File(context.filesDir, "miniapps/$miniAppId/screens/$screenId.yaml")
        if (!yamlFile.exists()) {
            throw MiniAppException("Screen not found: $cacheKey")
        }
        
        // Parse YAML
        val yaml = yamlFile.readText()
        val screen = screenParser.parse(yaml)
        
        // Save in cache
        screenCache.put(cacheKey, screen)
        
        return screen
    }
    
    /**
     * Renders a screen as composable.
     */
    @Composable
    fun Render(screen: Screen) {
        screenRenderer.render(screen)
    }
    
    /**
     * Returns the routes of the mini-app.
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
     * Clears the cache of the mini-app.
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
    
    // ... more parseo methods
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
        // List screen implementation
        // Usa screen.items, screen.filter, screen.search, etc.
    }
    
    @Composable
    private fun DetailScreen(screen: Screen) {
        // Detail screen implementation
    }
    
    @Composable
    private fun FormScreen(screen: Screen) {
        // Form screen implementation
    }
    
    // ... more implementaciones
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
        // Delete all the entradas that empiezan with miniAppId
        val keysToRemove = cache.snapshot().keys.filter { it.startsWith("$miniAppId/") }
        keysToRemove.forEach { cache.remove(it) }
    }
    
    fun clear() {
        cache.evictAll()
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
        // Load screen asynchronously
        // ...
    }
    
    screen?.let {
        interpreter.Render(it)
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

## Cache

### Strategy

1. **Interpreted screens:** in-memory cache (LRU, 50 screens)
2. **Entities:** in-memory cache (LRU, 20 entities)
3. **Themes:** in-memory cache (LRU, 10 themes)
4. **YAML files:** disk cache (until uninstall)

### Invalidation

- On install: do not invalidate (new mini-app)
- On update: invalidate the mini-app cache
- On uninstall: invalidate the mini-app cache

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

1. Implement `MiniAppInterpreter`
2. Implement `ScreenParser`
3. Implement `ScreenRenderer`
4. Implement `ScreenCache`
5. Tests unitarios
