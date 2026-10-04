# Plugins de Fábrica — Magec Platform

## Visión general

Los **plugins de fábrica** son módulos compilados en el APK que aportan funcionalidad completa y lista para usar. El desarrollador solo declara `plugins: [payments]` en `app.yaml` y obtiene toda la funcionalidad sin escribir código.

## Principios

1. **Cero código** — el desarrollador solo declara plugins en `app.yaml`
2. **UI consistente** — todos los plugins usan Material 3 y el tema de la app
3. **Integración completa** — cada plugin aporta UI + lógica + servicios
4. **Configuración declarativa** — todo se configura en `app.yaml`
5. **Compilado estático** — sin restricciones de Google Play
6. **Extensible** — cualquiera puede crear un plugin de fábrica

## Catálogo de plugins

| Plugin | Funcionalidad | UI incluida | Servicios |
|--------|---------------|-------------|-----------|
| **payments** | Pagos con tarjeta, suscripciones | Pantalla de checkout, historial | Stripe, PayPal |
| **analytics** | Analítica de eventos | Dashboard de métricas | Firebase, Mixpanel |
| **push** | Notificaciones push | Pantalla de configuración | FCM, OneSignal |
| **maps** | Mapas y geolocalización | Mapa interactivo, lista de lugares | Google Maps, Mapbox |
| **chat** | Chat en tiempo real | Lista de chats, pantalla de chat | WebSocket, Firebase |
| **social-auth** | Login social | Botones de login social | Google, Facebook, Apple |
| **file-storage** | Subida/descarga de archivos | Selector de archivos, galería | S3, Firebase Storage |
| **sync** | Sincronización offline | Estado de sync, resolución de conflictos | Room + backend |
| **i18n** | Internacionalización | Selector de idioma | flutter_localizations |
| **theme** | Temas personalizables | Selector de tema | Material 3 dynamic color |

## Uso en app.yaml

```yaml
schema: "1.0"
app:
  name: "MyApp"
  id: "com.example.myapp"
  version: "1.0.0"
  versionCode: 1
  minSdk: 26
  targetSdk: "latest"

plugins:
  - id: "payments"
    version: "1.0.0"
    source: local
    config:
      stripeKey: "pk_test_..."
      currency: "USD"
  - id: "analytics"
    version: "1.0.0"
    source: local
    config:
      provider: "firebase"
  - id: "push"
    version: "1.0.0"
    source: local
    config:
      provider: "fcm"
  - id: "maps"
    version: "1.0.0"
    source: local
    config:
      provider: "google"
      apiKey: "secret:MAPS_API_KEY"
  - id: "chat"
    version: "1.0.0"
    source: local
    config:
      websocketUrl: "wss://..."
  - id: "social-auth"
    version: "1.0.0"
    source: local
    config:
      providers: ["google", "apple"]
  - id: "file-storage"
    version: "1.0.0"
    source: local
    config:
      provider: "s3"
      bucket: "my-bucket"
  - id: "sync"
    version: "1.0.0"
    source: local
  - id: "i18n"
    version: "1.0.0"
    source: local
    config:
      languages: ["en", "es", "fr"]
  - id: "theme"
    version: "1.0.0"
    source: local
    config:
      dynamicColor: true
```

## Estructura de un plugin

```
magec-runtime-android/src/main/kotlin/com/magec/runtime/plugins/
├── payments/
│   ├── PaymentsPlugin.kt          # Implementación del plugin
│   ├── PaymentsScreen.kt          # UI: checkout, historial
│   ├── PaymentsRepository.kt      # Lógica de negocio
│   └── PaymentsService.kt         # Integración con Stripe/PayPal
├── analytics/
│   ├── AnalyticsPlugin.kt
│   ├── AnalyticsDashboard.kt      # UI: métricas
│   └── AnalyticsService.kt        # Integración con Firebase/Mixpanel
├── push/
│   ├── PushPlugin.kt
│   ├── PushSettingsScreen.kt      # UI: configuración
│   └── PushService.kt             # Integración con FCM/OneSignal
├── maps/
│   ├── MapsPlugin.kt
│   ├── MapScreen.kt               # UI: mapa interactivo
│   └── MapsService.kt             # Integración con Google Maps/Mapbox
├── chat/
│   ├── ChatPlugin.kt
│   ├── ChatListScreen.kt          # UI: lista de chats
│   ├── ChatScreen.kt              # UI: pantalla de chat
│   └── ChatService.kt             # WebSocket/Firebase
├── social_auth/
│   ├── SocialAuthPlugin.kt
│   └── SocialAuthService.kt       # Google/Facebook/Apple
├── file_storage/
│   ├── FileStoragePlugin.kt
│   ├── FilePickerScreen.kt        # UI: selector de archivos
│   └── FileStorageService.kt      # S3/Firebase Storage
├── sync/
│   ├── SyncPlugin.kt
│   ├── SyncStatusScreen.kt        # UI: estado de sync
│   └── SyncService.kt             # Room + backend
├── i18n/
│   ├── I18nPlugin.kt
│   └── LanguageSelectorScreen.kt  # UI: selector de idioma
└── theme/
    ├── ThemePlugin.kt
    └── ThemeSelectorScreen.kt     # UI: selector de tema
```

## Interfaz de plugin

```kotlin
interface MagecPlugin {
    val id: String
    val version: String
    
    /** Registra el plugin en el PluginRegistry */
    fun register(registry: PluginRegistry)
    
    /** Pantallas que aporta el plugin */
    fun screens(): List<PluginScreen>
    
    /** Configuración del plugin */
    fun config(): PluginConfig?
    
    /** Si el plugin está activo por defecto */
    val enabledByDefault: Boolean get() = true
}

data class PluginScreen(
    val route: String,
    val label: String,
    val composable: @Composable (navController: NavController) -> Unit
)

interface PluginConfig {
    val values: Map<String, String>
}
```

## Generación de código

El `AppGenerator` genera:

1. **MagecApp.kt** — registra plugins al arrancar:
```kotlin
class MagecApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin { ... }
        initializePlugins()
    }
    
    private fun initializePlugins() {
        val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
        val paymentsPlugin = PaymentsPlugin()
        registry.registerPlugin(paymentsPlugin)
        // ...
    }
}
```

2. **NavGraph.kt** — registra pantallas de plugins:
```kotlin
@Composable
fun MagecNavGraph() {
    val navController = rememberNavController()
    // ...
    
    // Plugin screens
    val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
    val pluginScreens = registry.activeScreens()
    
    NavHost(...) {
        // App screens
        composable("home") { HomeScreen(...) }
        
        // Plugin screens
        pluginScreens.forEach { screen ->
            composable(screen.route) { screen.composable(navController) }
        }
    }
}
```

## Activación/desactivación en runtime

```kotlin
// Obtener el registry
val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()

// Desactivar un plugin
registry.disablePlugin("payments")

// Activar un plugin
registry.enablePlugin("analytics")

// Verificar si un plugin está activo
if (registry.isActive("payments")) {
    // ...
}
```

## Crear un plugin de fábrica

1. Crear el directorio `plugins/<plugin-id>/`
2. Implementar `MagecPlugin`:
```kotlin
class MyPlugin : MagecPlugin {
    override val id = "myplugin"
    override val version = "1.0.0"
    
    override fun register(registry: PluginRegistry) {
        registry.registerAction("myplugin.action") { input ->
            // Lógica
            ActionResult.Success(mapOf("result" to "ok"))
        }
    }
    
    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen("myplugin/screen", "My Screen") { navController ->
            MyScreen(navController)
        }
    )
    
    override fun config(): PluginConfig? = null
}
```

3. Registrar en `AppGenerator` (generación de código)
4. Añadir al catálogo en `FACTORY-PLUGINS.md`

## Limitaciones

1. **Requiere recompilar** — añadir un plugin nuevo requiere recompilar el APK
2. **Tamaño del APK** — cada plugin añade tamaño al APK
3. **No dinámico** — no se pueden añadir plugins en runtime (eso es Fase 2 con mini-apps)

## Próximos pasos

1. **Fase 1:** Infraestructura base (completada)
2. **Fase 2:** Implementar plugins específicos (payments, analytics, etc.)
3. **Fase 3:** Integración con `NavGraph` para registro dinámico de pantallas
4. **Fase 4:** Tests de integración
5. **Fase 5:** Documentación de usuario
