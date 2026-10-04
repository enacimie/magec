# Diseño: MiniAppRegistry

## Visión general

El MiniAppRegistry es el componente que gestiona las mini-apps instaladas. Mantiene un registro de todas las mini-apps, su estado (activada/desactivada) y proporciona acceso a sus pantallas para el NavGraph.

## Responsabilidades

1. **Registrar** mini-apps instaladas
2. **Desregistrar** mini-apps desinstaladas
3. **Activar/desactivar** mini-apps
4. **Proporcionar rutas** de pantallas al NavGraph
5. **Persistir** el registro entre sesiones

## Arquitectura

```
MiniAppRegistry
├── RegistryStorage (persistencia JSON)
├── MiniAppDiscovery (descubrimiento de mini-apps)
└── RouteProvider (proveedor de rutas)
```

## Flujo de registro

```
1. MiniAppRegistry.register(miniApp)
   └── Guardar en registry.json
   └── Notificar a observadores
   
2. MiniAppRegistry.unregister(miniAppId)
   └── Eliminar de registry.json
   └── Notificar a observadores
   
3. MiniAppRegistry.toggle(miniAppId)
   └── Cambiar isEnabled en registry.json
   └── Notificar a observadores
   
4. MiniAppRegistry.getRoutes()
   └── Leer registry.json
   └── Filtrar mini-apps activas
   └── Obtener rutas de cada mini-app
   └── Retornar List<PluginScreen>
```

## Componentes

### MiniAppRegistry

```kotlin
class MiniAppRegistry(
    private val context: Context,
    private val storage: RegistryStorage
) {
    private val _miniApps = MutableStateFlow<List<MiniApp>>(emptyList())
    val miniApps: StateFlow<List<MiniApp>> = _miniApps.asStateFlow()
    
    init {
        // Cargar registro al inicializar
        _miniApps.value = storage.load()
    }
    
    /**
     * Registra una mini-app instalada.
     */
    fun register(miniApp: MiniApp) {
        val current = _miniApps.value.toMutableList()
        
        // Eliminar si ya existe
        current.removeAll { it.id == miniApp.id }
        
        // Añadir nueva
        current.add(miniApp)
        
        // Guardar y notificar
        _miniApps.value = current
        storage.save(current)
    }
    
    /**
     * Desregistra una mini-app.
     */
    fun unregister(miniAppId: String) {
        val current = _miniApps.value.toMutableList()
        current.removeAll { it.id == miniAppId }
        
        _miniApps.value = current
        storage.save(current)
    }
    
    /**
     * Activa/desactiva una mini-app.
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
     * Obtiene una mini-app por ID.
     */
    fun get(miniAppId: String): MiniApp? {
        return _miniApps.value.find { it.id == miniAppId }
    }
    
    /**
     * Obtiene todas las mini-apps.
     */
    fun getAll(): List<MiniApp> {
        return _miniApps.value
    }
    
    /**
     * Obtiene las mini-apps activas.
     */
    fun getActive(): List<MiniApp> {
        return _miniApps.value.filter { it.isEnabled }
    }
    
    /**
     * Obtiene las rutas de las mini-apps activas.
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
                        // La pantalla se renderiza dinámicamente
                        // por el MiniAppInterpreter
                        MiniAppScreen(route = route, navController = navController)
                    }
                }
                ?: emptyList()
        }
    }
    
    /**
     * Verifica si una mini-app está instalada.
     */
    fun isInstalled(miniAppId: String): Boolean {
        return _miniApps.value.any { it.id == miniAppId }
    }
    
    /**
     * Verifica si una mini-app está activa.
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
     * Carga el registro desde disco.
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
     * Guarda el registro en disco.
     */
    fun save(miniApps: List<MiniApp>) {
        registryFile.parentFile?.mkdirs()
        val json = gson.toJson(miniApps)
        registryFile.writeText(json)
    }
    
    /**
     * Limpia el registro.
     */
    fun clear() {
        registryFile.delete()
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

### Ubicación

```
/data/miniapps/registry.json
```

## Manejo de errores

```kotlin
sealed class MiniAppException(message: String) : Exception(message) {
    class RegistryFull(message: String) : MiniAppException(message)
    class MiniAppNotFound(message: String) : MiniAppException(message)
    class InvalidMiniApp(message: String) : MiniAppException(message)
}
```

## Rendimiento

### Objetivos

- **Carga de registro:** < 10ms
- **Obtención de rutas:** < 50ms
- **Persistencia:** < 20ms

### Optimizaciones

1. **Caché en memoria** — StateFlow con las mini-apps
2. **Lazy loading** — rutas solo cuando se necesitan
3. **Persistencia asíncrona** — no bloquear UI

## Seguridad

1. **Validación de datos** — mini-apps válidas
2. **Límite de tamaño** — registro < 1MB
3. **Límite de mini-apps** — máximo 50 mini-apps

## Próximos pasos

1. Implementar `MiniAppRegistry`
2. Implementar `RegistryStorage`
3. Integrar con `NavGraph`
4. Tests unitarios
5. Tests de integración
