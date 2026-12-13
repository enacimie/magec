# Factory Plugins - Magec Platform

## Overview

**Factory plugins** are modules compiled into the APK that bring complete, ready-to-use functionality. The developer only declares `plugins: [payments]` in `app.yaml` and gets all the functionality without writing code.

## Principles

1. **Zero code** - the developer only declares plugins in `app.yaml`
2. **Consistent UI** - all plugins use Material 3 and the app theme
3. **Full integration** - each plugin brings UI + logic + services
4. **Declarative configuration** - everything is configured in `app.yaml`
5. **Static compilation** - no Google Play restrictions
6. **Extensible** - anyone can create a factory plugin

## Plugin catalog

| Plugin | Functionality | Included UI | Services |
|--------|---------------|-------------|-----------|
| **payments** | Card payments, subscriptions | Checkout screen, history | Stripe, PayPal |
| **analytics** | Event analytics | Metrics dashboard | Firebase, Mixpanel |
| **push** | Push notifications | Settings screen | FCM, OneSignal |
| **maps** | Maps and geolocation | Interactive map, places list | Google Maps, Mapbox |
| **chat** | Real-time chat | Chat list, chat screen | WebSocket, Firebase |
| **social-auth** | Social login | Social login buttons | Google, Facebook, Apple |
| **file-storage** | File upload/download | File picker, gallery | S3, Firebase Storage |
| **sync** | Offline sync | Sync status, conflict resolution | Room + backend |
| **i18n** | Internationalization | Language picker | flutter_localizations |
| **theme** | Customizable themes | Theme picker | Material 3 dynamic color |

## Usage in app.yaml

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

## Plugin structure

```
magec-runtime-android/src/main/kotlin/com/magec/runtime/plugins/
├── payments/
│   ├── PaymentsPlugin.kt          # Plugin implementation
│   ├── PaymentsScreen.kt          # UI: checkout, history
│   ├── PaymentsRepository.kt      # Business logic
│   └── PaymentsService.kt         # Stripe/PayPal integration
├── analytics/
│   ├── AnalyticsPlugin.kt
│   ├── AnalyticsDashboard.kt      # UI: metrics
│   └── AnalyticsService.kt        # Firebase/Mixpanel integration
├── push/
│   ├── PushPlugin.kt
│   ├── PushSettingsScreen.kt      # UI: settings
│   └── PushService.kt             # FCM/OneSignal integration
├── maps/
│   ├── MapsPlugin.kt
│   ├── MapScreen.kt               # UI: interactive map
│   └── MapsService.kt             # Google Maps/Mapbox integration
├── chat/
│   ├── ChatPlugin.kt
│   ├── ChatListScreen.kt          # UI: chat list
│   ├── ChatScreen.kt              # UI: chat screen
│   └── ChatService.kt             # WebSocket/Firebase
├── social_auth/
│   ├── SocialAuthPlugin.kt
│   └── SocialAuthService.kt       # Google/Facebook/Apple
├── file_storage/
│   ├── FileStoragePlugin.kt
│   ├── FilePickerScreen.kt        # UI: file picker
│   └── FileStorageService.kt      # S3/Firebase Storage
├── sync/
│   ├── SyncPlugin.kt
│   ├── SyncStatusScreen.kt        # UI: sync status
│   └── SyncService.kt             # Room + backend
├── i18n/
│   ├── I18nPlugin.kt
│   └── LanguageSelectorScreen.kt  # UI: language picker
└── theme/
    ├── ThemePlugin.kt
    └── ThemeSelectorScreen.kt     # UI: theme picker
```

## Plugin interface

```kotlin
interface MagecPlugin {
    val id: String
    val version: String
    
    /** Registers the plugin in the PluginRegistry */
    fun register(registry: PluginRegistry)
    
    /** Screens provided by the plugin */
    fun screens(): List<PluginScreen>
    
    /** Plugin configuration */
    fun config(): PluginConfig?
    
    /** Whether the plugin is active by default */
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

## Code generation

The `AppGenerator` generates:

1. **MagecApp.kt** - registers plugins at startup:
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

2. **NavGraph.kt** - registers plugin screens:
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

## Runtime enable/disable

```kotlin
// Get the registry
val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()

// Disable a plugin
registry.disablePlugin("payments")

// Enable a plugin
registry.enablePlugin("analytics")

// Check whether a plugin is active
if (registry.isActive("payments")) {
    // ...
}
```

## Creating a factory plugin

1. Create the `plugins/<plugin-id>/` directory
2. Implement `MagecPlugin`:
```kotlin
class MyPlugin : MagecPlugin {
    override val id = "myplugin"
    override val version = "1.0.0"
    
    override fun register(registry: PluginRegistry) {
        registry.registerAction("myplugin.action") { input ->
            // Logic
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

3. Register it in `AppGenerator` (code generation)
4. Add it to the catalog in `FACTORY-PLUGINS.md`

## Limitations

1. **Requires recompiling** - adding a new plugin requires recompiling the APK
2. **APK size** - each plugin adds size to the APK
3. **Not dynamic** - plugins cannot be added at runtime (that is Phase 2 with mini-apps)

## Next steps

1. **Phase 1:** Base infrastructure (completed)
2. **Phase 2:** Implement specific plugins (payments, analytics, etc.)
3. **Phase 3:** Integration with `NavGraph` for dynamic screen registration
4. **Phase 4:** Integration tests
5. **Phase 5:** User documentation
