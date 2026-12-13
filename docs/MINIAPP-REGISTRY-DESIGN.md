# Design: MiniAppRegistry

## Overview

The MiniAppRegistry component manages installed mini-apps. It keeps a registry of all mini-apps, their state (enabled/disabled) and provides access to their screens for the NavGraph.

## Responsibilities

1. **Record** mini-apps installed
2. **Unregister** mini-apps desinstalled
3. **Enable/disable** mini-apps
4. **Provide routes** of screens to the NavGraph
5. **Persist** the registry across sessions

## Architecture

```
MiniAppRegistry
├── RegistryStorage (persistencia JSON)
├── MiniAppDiscovery (descubrimiento of mini-apps)
└── RouteProvider (proveedor routes)
```

## record Flow

```
1. MiniAppRegistry.register(miniApp)
   └── Save in registry.json
   └── Notify to observadores
   
2. MiniAppRegistry.unregister(miniAppId)
   └── registry Delete.json
   └── Notify to observadores
   
3. MiniAppRegistry.toggle(miniAppId)
   └── Change isEnabled in registry.json
   └── Notify to observadores
   
4. MiniAppRegistry.getRoutes()
   └── Read registry.json
   └── Filter mini-apps active
   └── Get each routes mini-app
   └── Return List<PluginScreen>
```

## Components

### MiniAppRegistry

```kotlin
class MiniAppRegistry(
    private val context: Context,
    private val storage: RegistryStorage
) {
    private val _miniApps = MutableStateFlow<List<MiniApp>>(emptyList())
    val miniApps: StateFlow<List<MiniApp>> = _miniApps.asStateFlow()
    
    init {
        // Load record on the inicializar
        _miniApps.value = storage.load()
    }
    
    /**
     * Records a mini-app installed.
     */
    fun register(miniApp: MiniApp) {
        val current = _miniApps.value.toMutableList()
        
        // Delete if ya exists
        current.removeAll { it.id == miniApp.id }
        
        // Add new
        current.add(miniApp)
        
        // Save and notify
        _miniApps.value = current
        storage.save(current)
    }
    
    /**
     * Unregisters a mini-app.
     */
    fun unregister(miniAppId: String) {
        val current = _miniApps.value.toMutableList()
        current.removeAll { it.id == miniAppId }
        
        _miniApps.value = current
        storage.save(current)
    }
    
    /**
     * Activa/desactive a mini-app.
     */
    fun toggle(miniAppId: String) {
        val current = _miniApps.value.toMutableList()
        val index = current.indexOfFirst { it.id == miniAppId }
        
        if (index >= 0) {
            current[index] = current[index].copy(isEnabled = !current[index].isEnabled)
            _miniApps.value = current
            storage.save(current)
        }
    }
    
    /**
     * Returns a mini-app for ID.
     */
    fun get(miniAppId: String): MiniApp? {
        return _miniApps.value.find { it.id == miniAppId }
    }
    
    /**
     * Returns all the mini-apps.
     */
    fun getAll(): List<MiniApp> {
        return _miniApps.value
    }
    
    /**
     * Returns the mini-apps active.
     */
    fun getActive(): List<MiniApp> {
        return _miniApps.value.filter { it.isEnabled }
    }
    
    /**
     * Returns the routes in mini-apps active.
     */
    fun getRoutes(): List<PluginScreen> {
        return getActive().flatMap { miniApp ->
            val screensDir = File(context.filesDir, "miniapps/installed/${miniApp.id}/screens")
            if (!screensDir.exists()) return@flatMap emptyList()
            
            screensDir.listFiles()
                ?.filter { it.extension == "yaml" }
                ?.map { file ->
                    val screenId = file.nameWithoutExtension
                    val route = "${miniApp.id}/$screenId"
                    PluginScreen(
                        route = route,
                        label = screenId.replaceFirstChar { it.uppercase() }
                    ) { navController ->
                        // The screen to renders dynamically
                        // for the MiniAppInterpreter
                        MiniAppScreen(route = route, navController = navController)
                    }
                }
                ?: emptyList()
        }
    }
    
    /**
     * Checks if a mini-app is installed.
     */
    fun isInstalled(miniAppId: String): Boolean {
        return _miniApps.value.any { it.id == miniAppId }
    }
    
    /**
     * Checks if a mini-app is enables.
     */
    fun isActive(miniAppId: String): Boolean {
        return _miniApps.value.any { it.id == miniAppId && it.isEnabled }
    }
}
```

### RegistryStorage

```kotlin
class RegistryStorage(
    private val context: Context
) {
    private val registryFile = File(context.filesDir, "miniapps/registry.json")
    
    /**
     * Loads the record from disk.
     */
    fun load(): List<MiniApp> {
        if (!registryFile.exists()) return emptyList()
        
        return try {
            val json = registryFile.readText()
            val type = object : TypeToken<List<MiniApp>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    /**
     * Saves the record on disk.
     */
    fun save(miniApps: List<MiniApp>) {
        registryFile.parentFile?.mkdirs()
        val json = gson.toJson(miniApps)
        registryFile.writeText(json)
    }
    
    /**
     * Clears the record.
     */
    fun clear() {
        registryFile.delete()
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

## Persistencia

### Formato JSON

```json
[
  {
    "id": "com.example.miniapp",
    "name": "My Mini App",
    "version": "1.0.0",
    "description": "A mini app for Magec",
    "icon": "assets/icon.png",
    "author": {
      "name": "Example Inc.",
      "url": "https://example.com"
    },
    "category": "productivity",
    "tags": ["tasks", "productivity"],
    "rating": 4.5,
    "size": 102400,
    "minAppVersion": "1.0.0",
    "targetAppVersion": "1.0.0",
    "isEnabled": true,
    "installedAt": "2026-10-04T12:00:00Z"
  }
]
```

### Location

```
/data/miniapps/registry.json
```

## Error handling

```kotlin
sealed class MiniAppException(message: String) : Exception(message) {
    class RegistryFull(message: String) : MiniAppException(message)
    class MiniAppNotFound(message: String) : MiniAppException(message)
    class InvalidMiniApp(message: String) : MiniAppException(message)
}
```

## Performance

### Objetivos

- **record loads:** < 10ms
- **Routes retrieval:** < 50ms
- **Persistencia:** < 20ms

### Optimizations

1. **Cache in memory** - StateFlow with the mini-apps
2. **lazy loading** - routes only when to need
3. **asynchronous persistencia** - do not block the UI

## Security

1. **Validation data** - mini-apps valid
2. **size limit** - record < 1MB
3. **Limit of mini-apps** - maximum 50 mini-apps

## Next steps

1. Implement `MiniAppRegistry`
2. Implement `RegistryStorage`
3. Integrate with `NavGraph`
4. Tests unitarios
5. Integration tests
