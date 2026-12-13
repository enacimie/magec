# Design: Installable Mini-apps (Phase 2)

## Overview

Mini-apps are packages of screens defined in YAML installed from an internal store. Unlike factory plugins (compiled into the APK), mini-apps are downloaded and verified at runtime.

## Principios

1. **No code** - mini-apps are data (YAML), not code
2. **Verification** - they are verified with a hash or signature before installing
3. **Isolation** - each mini-app has its own namespace
4. **Offline-first** - they are cached locally for offline use
5. **100% App Store compliant** - no dynamic code loading

## Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Magec App (Host)                             │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Plugin      │  │ MiniApp      │  │ MiniApp                 │    │
│  │ Registry    │  │ Manager      │  │ Interpreter             │    │
│  │ (factory)    │  │ (download)   │  │ (YAML -> Compose)       │    │
│  └─────────────┘  └──────────────┘  └─────────────────────────┘    │
│         │                  │                      │                  │
│         ▼                  ▼                      ▼                  │
│  ┌─────────────────────────────────────────────────────────────┐   │
│  │                    NavGraph                                  │   │
│  │  - Factory plugin screens                                      │   │
│  │  - Installed mini-app screens                                │   │
│  └─────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────┘
                              │
                              ▼ HTTPS
┌─────────────────────────────────────────────────────────────────────┐
│                        Store Interno                                │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Catalog      │  │ Packages     │  │ Verification            │    │
│  │ (JSON)      │  │ (ZIP)        │  │ (hash/firma)            │    │
│  └─────────────┘  └──────────────┘  └─────────────────────────┘    │
└─────────────────────────────────────────────────────────────────────┘
```

## Mini-app structure

```
my-miniapp/
├── manifest.json          # Mini-app metadata
├── screens/
│   ├── home.yaml          # Main screen
│   ├── detail.yaml        # Detail screen
│   └── form.yaml          # Form screen
├── entities.yaml          # Entities it uses (optional)
├── theme.yaml             # Specific theme (optional)
└── assets/                # Resources (images, icons)
    ├── icon.png
    └── logo.png
```

### manifest.json

```json
{
  "id": "com.example.miniapp",
  "name": "My Mini App",
  "version": "1.0.0",
  "description": "A mini app for Magec",
  "icon": "assets/icon.png",
  "author": "Example Inc.",
  "permissions": ["internet"],
  "screens": ["home", "detail", "form"],
  "entities": ["Task", "Category"],
  "theme": {
    "primary": "#2563EB",
    "secondary": "#7C3AED"
  },
  "minAppVersion": "1.0.0",
  "targetAppVersion": "1.0.0"
}
```

### screens/home.yaml

```yaml
type: list
entity: Task
label: "Tasks"
items:
  title: title
  subtitle: description
actions:
  - type: navigate
    icon: add
    route: form
```

### entities.yaml

```yaml
Task:
  label: "Task"
  pluralLabel: "Tasks"
  fields:
    title:
      type: text
      required: true
      label: "Title"
    description:
      type: longText
      optional: true
      label: "Description"
    completed:
      type: boolean
      default: "false"
      label: "Completed"
```

## Installation flow

```
1. The user opens the internal store
   └── MiniAppStoreScreen shows the catalog
   
2. The user selects a mini-app
   └── MiniAppManager.download(miniAppId)
       └── GET /store/miniapps/{id}/download
       └── Verify the package hash/signature
       └── Unzip into /data/miniapps/{id}/
       └── Register in the MiniAppRegistry
   
3. Mini-app disponible
   └── NavGraph registers the mini-app screens
   └── MiniAppInterpreter interprets the YAML
   └── Screens render with Compose
```

## Render flow

```
1. Usuario navega a miniapp/home
   └── NavGraph: composable("miniapp/home") { ... }
   
2. MiniAppInterpreter.load("miniapp/home")
   └── Leer /data/miniapps/miniapp/screens/home.yaml
   └── Parsear YAML a Screen
   └── Retornar Screen
   
3. MiniAppInterpreter.render(screen)
   └── ScreenRenderer.render(screen)
       └── Compose: ListScreen(screen)
```

## Componentes principales

### MiniAppManager

```kotlin
class MiniAppManager(
    private val context: Context,
    private val httpClient: HttpClient,
    private val verifier: MiniAppVerifier
) {
    suspend fun download(miniAppId: String): MiniApp
    suspend fun install(miniApp: MiniApp): Boolean
    suspend fun uninstall(miniAppId: String): Boolean
    suspend fun update(miniAppId: String): MiniApp
    fun getInstalled(): List<MiniApp>
    fun isInstalled(miniAppId: String): Boolean
}
```

### MiniAppInterpreter

```kotlin
class MiniAppInterpreter(
    private val screenRenderer: ScreenRenderer
) {
    suspend fun load(miniAppId: String, screenId: String): Screen
    suspend fun render(screen: Screen): @Composable () -> Unit
    fun getRoutes(miniAppId: String): List<String>
}
```

### MiniAppVerifier

```kotlin
class MiniAppVerifier {
    fun verify(packageBytes: ByteArray, expectedHash: String): Boolean
    fun verifySignature(packageBytes: ByteArray, signature: String, publicKey: String): Boolean
}
```

### MiniAppRegistry

```kotlin
class MiniAppRegistry {
    fun register(miniApp: MiniApp)
    fun unregister(miniAppId: String)
    fun get(miniAppId: String): MiniApp?
    fun getAll(): List<MiniApp>
    fun getRoutes(): List<PluginScreen>
}
```

## Store interno

### Store API

```
GET /store/miniapps                    # List mini-apps
GET /store/miniapps/{id}               # Get metadata
GET /store/miniapps/{id}/download      # Download package
GET /store/miniapps/{id}/icon          # Get icon
```

### Catalog response

```json
{
  "miniapps": [
    {
      "id": "com.example.miniapp",
      "name": "My Mini App",
      "version": "1.0.0",
      "description": "A mini app for Magec",
      "icon": "https://store.example.com/miniapps/com.example.miniapp/icon.png",
      "size": 102400,
      "hash": "sha256:abc123...",
      "signature": "base64:xyz789..."
    }
  ]
}
```

## Security

1. **Integrity verification** - SHA-256 hash of the package
2. **Signature verification** - ECDSA signature of the package
3. **Declarative permissions** - each mini-app declares its permissions
4. **Isolation** - each mini-app has its own directory
5. **Sandbox** - mini-apps cannot access other mini-apps' data

## Cache

```
/data/miniapps/
├── cache/                    # Paquetes descargados
│   └── {miniapp-id}.zip
├── installed/                # Mini-apps instaladas
│   └── {miniapp-id}/
│       ├── manifest.json
│       ├── screens/
│       ├── entities.yaml
│       └── assets/
└── registry.json             # Registry of installed mini-apps
```

## NavGraph integration

```kotlin
@Composable
fun MagecNavGraph() {
    val navController = rememberNavController()
    
    // Plugin screens (factory)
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

## Comparison: factory plugins vs mini-apps

| Aspect | Factory plugins | Mini-apps |
|---------|-------------------|-----------|
| Compilation | In the APK | At runtime |
| Size | Adds to the APK | Downloaded |
| Updates | Requires recompiling | Runtime download |
| Code | Yes (Kotlin) | No (YAML only) |
| Complex logic | Yes | No (UI and data only) |
| App Store compliant | Yes | Yes |
| Offline | Yes | Yes (cached) |

## Limitations

1. **No complex logic** - mini-apps can only define screens and data
2. **Performance** - interpreted screens are slower than compiled ones
3. **Store dependency** - requires a server or repository
4. **Verification** - requires hash/signature infrastructure

## Next steps

1. **Phase 2.1:** MiniAppManager (download, verification, installation)
2. **Fase 2.2:** MiniAppInterpreter (YAML → Compose)
3. **Phase 2.3:** MiniAppRegistry (mini-app management)
4. **Fase 2.4:** Store interno (API REST)
5. **Phase 2.5:** User interface (store screen)
