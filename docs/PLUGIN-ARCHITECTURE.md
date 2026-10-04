# Arquitectura de Plugins de Fábrica

## Visión general

Los plugins de fábrica son módulos compilados en el APK que aportan funcionalidad completa y lista para usar. Este documento describe la arquitectura técnica del sistema.

## Componentes principales

### 1. MagecPlugin (interfaz)

```kotlin
interface MagecPlugin {
    val id: String
    val version: String
    fun register(registry: PluginRegistry)
    fun screens(): List<PluginScreen>
    fun config(): PluginConfig?
    val enabledByDefault: Boolean get() = true
}
```

**Responsabilidades:**
- Identificar el plugin (`id`, `version`)
- Registrar extensiones en `PluginRegistry`
- Aportar pantallas a `NavGraph`
- Proporcionar configuración

### 2. PluginRegistry

```kotlin
class PluginRegistry {
    // Gestión de plugins
    fun registerPlugin(plugin: MagecPlugin)
    fun enablePlugin(pluginId: String)
    fun disablePlugin(pluginId: String)
    fun isActive(pluginId: String): Boolean
    fun getPlugin(pluginId: String): MagecPlugin?
    fun registeredPlugins(): Map<String, MagecPlugin>
    fun activeScreens(): List<PluginScreen>
    
    // Extensiones
    fun registerAction(id: String, handler: ActionHandler)
    fun registerComponent(id: String, component: PluginComponent)
    fun registerFunction(id: String, fn: PluginFunction)
    fun registerValidator(id: String, validator: PluginValidator)
    fun registerAuthProvider(id: String, provider: AuthProvider)
    fun registerDataSource(id: String, source: DataSource)
}
```

**Responsabilidades:**
- Registrar plugins de fábrica
- Gestionar activación/desactivación
- Proveer acceso a extensiones
- Estado reactivo (`StateFlow`)

### 3. PluginScreen

```kotlin
data class PluginScreen(
    val route: String,
    val label: String,
    val composable: @Composable (navController: NavController) -> Unit
)
```

**Responsabilidades:**
- Definir una pantalla del plugin
- Ruta de navegación
- Composable de Compose

### 4. PluginConfig

```kotlin
interface PluginConfig {
    val values: Map<String, String>
}
```

**Responsabilidades:**
- Configuración declarativa del plugin
- Valores clave-valor

## Flujo de arranque

```
1. MagecApp.onCreate()
   └── startKoin { ... }
   └── initializePlugins()
       └── val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
       └── for each plugin in spec.plugins:
           └── val plugin = Plugin()
           └── plugin.setConfig(...)
           └── registry.registerPlugin(plugin)
               └── plugins[plugin.id] = plugin
               └── plugin.register(this)
                   └── registry.registerAction(...)
                   └── registry.registerComponent(...)
               └── if (plugin.enabledByDefault):
                   └── _activePlugins.value += plugin.id
```

## Flujo de navegación

```
1. MagecNavGraph()
   └── val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
   └── val pluginScreens = registry.activeScreens()
   └── NavHost(...) {
       └── // App screens
       └── composable("home") { ... }
       └── // Plugin screens (registered dynamically)
       └── pluginScreens.forEach { screen ->
           └── composable(screen.route) { navController ->
               └── screen.composable(navController)
           └── }
       └── }
   └── }
```

**Código generado en NavGraph.kt:**
```kotlin
@Composable
fun MagecNavGraph() {
    val navController = rememberNavController()
    val a11yView = LocalView.current
    val a11yContext = LocalContext.current
    
    val navigateLambda = "{ route -> if (route == \"back\") navController.popBackStack() else navController.navigate(route) }"
    
    // Plugin screens (registered dynamically)
    val pluginRegistry = KoinJavaComponent.getKoin().get<PluginRegistry>()
    val pluginScreens = pluginRegistry.activeScreens()
    pluginScreens.forEach { screen ->
        composable(screen.route) { navController ->
            screen.composable(navController)
        }
    }
    
    NavHost(
        navController = navController,
        startDestination = "home",
    ) {
        // App screens
        composable("home") { HomeScreen(...) }
        
        // Plugin screens
        pluginScreens.forEach { screen ->
            composable(screen.route) { navController ->
                screen.composable(navController)
            }
        }
    }
}
```

## Flujo de acciones

```
1. AppAction.CallPlugin(plugin, action, params)
   └── ActionDispatcher.dispatch()
       └── scope.launch {
           └── val result = pluginRegistry.dispatchAction("${plugin}.${action}", input)
           └── when (result) {
               └── is Success -> { /* ... */ }
               └── is Error -> { onShowSnackbar(result.message) }
           └── }
       └── }
```

## Generación de código

### MagecApp.kt

```kotlin
class MagecApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MagecApp)
            modules(
                databaseModule,
                repositoryModule,
                screenModule,
                runtimeModule,
                // ...
            )
        }
        initializePlugins()
    }
    
    private fun initializePlugins() {
        val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
        
        // Plugin: payments
        val paymentsPlugin = PaymentsPlugin()
        paymentsPlugin.setConfig(PaymentsConfig(stripeKey = "pk_test_...", currency = "USD"))
        registry.registerPlugin(paymentsPlugin)
        
        // Plugin: analytics
        val analyticsPlugin = AnalyticsPlugin()
        registry.registerPlugin(analyticsPlugin)
    }
}
```

### NavGraph.kt

```kotlin
@Composable
fun MagecNavGraph() {
    val navController = rememberNavController()
    val a11yView = LocalView.current
    val a11yContext = LocalContext.current
    
    val navigateLambda = "{ route -> if (route == \"back\") navController.popBackStack() else navController.navigate(route) }"
    
    val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
    val pluginScreens = registry.activeScreens()
    
    NavHost(
        navController = navController,
        startDestination = "home",
    ) {
        // App screens
        composable("home") { HomeScreen(...) }
        
        // Plugin screens
        pluginScreens.forEach { screen ->
            composable(screen.route) { screen.composable(navController) }
        }
    }
}
```

## Extensibilidad

### Añadir una acción

```kotlin
class MyPlugin : MagecPlugin {
    override fun register(registry: PluginRegistry) {
        registry.registerAction("myplugin.doSomething") { input ->
            val param = input.params["param"] as? String
            // Lógica
            ActionResult.Success(mapOf("result" to "ok"))
        }
    }
}
```

### Añadir un componente UI

```kotlin
class MyPlugin : MagecPlugin {
    override fun register(registry: PluginRegistry) {
        registry.registerComponent("myplugin.widget", object : PluginComponent {
            @Composable
            override fun Render() {
                MyWidget()
            }
        })
    }
}
```

### Añadir un data source

```kotlin
class MyPlugin : MagecPlugin {
    override fun register(registry: PluginRegistry) {
        registry.registerDataSource("myplugin.api", object : DataSource {
            override suspend fun fetch(endpoint: String): Any? {
                // Lógica de fetch
            }
        })
    }
}
```

## Seguridad

1. **Validación de configuración** — los plugins validan su configuración al registrarse
2. **Aislamiento** — cada plugin tiene su propio namespace de acciones
3. **Permisos** — los plugins declaran permisos en `manifest.json`
4. **Firma** — los plugins de fábrica están firmados con el APK

## Testing

### Unit tests

```kotlin
class PaymentsPluginTest {
    @Test
    fun `register adds actions to registry`() {
        val registry = PluginRegistry()
        val plugin = PaymentsPlugin()
        plugin.register(registry)
        
        assertTrue(registry.getPlugin("payments") != null)
    }
    
    @Test
    fun `screens returns checkout and history`() {
        val plugin = PaymentsPlugin()
        val screens = plugin.screens()
        
        assertEquals(2, screens.size)
        assertEquals("payments/checkout", screens[0].route)
        assertEquals("payments/history", screens[1].route)
    }
}
```

### Integration tests

```kotlin
class PluginIntegrationTest {
    @Test
    fun `plugin screens are registered in NavGraph`() {
        // Given
        val registry = PluginRegistry()
        registry.registerPlugin(PaymentsPlugin())
        
        // When
        val screens = registry.activeScreens()
        
        // Then
        assertTrue(screens.any { it.route == "payments/checkout" })
    }
}
```

## Limitaciones y mitigaciones

| Limitación | Mitigación |
|------------|------------|
| Requiere recompilar | Documentar proceso de build |
| Tamaño del APK | Lazy loading de recursos |
| No dinámico | Fase 2 con mini-apps |
| Configuración estática | Configuración en runtime vía DataStore |

## Próximos pasos

1. **Fase 1:** Infraestructura base (completada)
2. **Fase 2:** Implementar plugins específicos
3. **Fase 3:** Integración con NavGraph
4. **Fase 4:** Tests de integración
5. **Fase 5:** Documentación de usuario
