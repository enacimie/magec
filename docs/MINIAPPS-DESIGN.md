# Diseño: Mini-apps Instalables (Fase 2)

## Visión general

Las mini-apps son paquetes de pantallas definidas en YAML que se instalan desde un store interno. A diferencia de los plugins de fábrica (compilados en el APK), las mini-apps se descargan y verifican en runtime.

## Principios

1. **Sin código** — las mini-apps son datos (YAML), no código
2. **Verificación** — se verifican con hash o firma antes de instalar
3. **Aislamiento** — cada mini-app tiene su propio espacio de nombres
4. **Offline-first** — se cachean localmente para uso sin conexión
5. **100% App Store compliant** — sin carga de código dinámico

## Arquitectura

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Magec App (Host)                             │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Plugin      │  │ MiniApp      │  │ MiniApp                 │    │
│  │ Registry    │  │ Manager      │  │ Interpreter             │    │
│  │ (fábrica)   │  │ (descarga)   │  │ (YAML → Compose)        │    │
│  └─────────────┘  └──────────────┘  └─────────────────────────┘    │
│         │                  │                      │                  │
│         ▼                  ▼                      ▼                  │
│  ┌─────────────────────────────────────────────────────────────┐   │
│  │                    NavGraph                                  │   │
│  │  - Pantallas de plugins de fábrica                          │   │
│  │  - Pantallas de mini-apps instaladas                        │   │
│  └─────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────┘
                              │
                              ▼ HTTPS
┌─────────────────────────────────────────────────────────────────────┐
│                        Store Interno                                │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Catálogo    │  │ Paquetes     │  │ Verificación            │    │
│  │ (JSON)      │  │ (ZIP)        │  │ (hash/firma)            │    │
│  └─────────────┘  └──────────────┘  └─────────────────────────┘    │
└─────────────────────────────────────────────────────────────────────┘
```

## Estructura de una mini-app

```
my-miniapp/
├── manifest.json          # Metadatos de la mini-app
├── screens/
│   ├── home.yaml          # Pantalla principal
│   ├── detail.yaml        # Pantalla de detalle
│   └── form.yaml          # Pantalla de formulario
├── entities.yaml          # Entidades que usa (opcional)
├── theme.yaml             # Tema específico (opcional)
└── assets/                # Recursos (imágenes, iconos)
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

## Flujo de instalación

```
1. Usuario abre el store interno
   └── MiniAppStoreScreen muestra catálogo
   
2. Usuario selecciona una mini-app
   └── MiniAppManager.download(miniAppId)
       └── GET /store/miniapps/{id}/download
       └── Verificar hash/firma del paquete
       └── Descomprimir en /data/miniapps/{id}/
       └── Registrar en MiniAppRegistry
   
3. Mini-app disponible
   └── NavGraph registra las pantallas de la mini-app
   └── MiniAppInterpreter interpreta el YAML
   └── Pantallas renderizan con Compose
```

## Flujo de renderizado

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

### API del store

```
GET /store/miniapps                    # Listar mini-apps
GET /store/miniapps/{id}               # Obtener metadatos
GET /store/miniapps/{id}/download      # Descargar paquete
GET /store/miniapps/{id}/icon          # Obtener icono
```

### Respuesta del catálogo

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

## Seguridad

1. **Verificación de integridad** — hash SHA-256 del paquete
2. **Verificación de firma** — firma ECDSA del paquete
3. **Permisos declarativos** — cada mini-app declara sus permisos
4. **Aislamiento** — cada mini-app tiene su propio directorio
5. **Sandbox** — las mini-apps no pueden acceder a datos de otras mini-apps

## Caché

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
└── registry.json             # Registro de mini-apps instaladas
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

## Comparación: Plugins de fábrica vs Mini-apps

| Aspecto | Plugins de fábrica | Mini-apps |
|---------|-------------------|-----------|
| Compilación | En el APK | En runtime |
| Tamaño | Añade al APK | Descargado |
| Actualización | Requiere recompilar | Descarga en runtime |
| Código | Sí (Kotlin) | No (solo YAML) |
| Lógica compleja | Sí | No (solo UI y datos) |
| App Store compliant | Sí | Sí |
| Offline | Sí | Sí (cacheado) |

## Limitaciones

1. **Sin lógica compleja** — las mini-apps solo pueden definir pantallas y datos
2. **Rendimiento** — las pantallas interpretadas son más lentas que las compiladas
3. **Dependencia del store** — requiere un servidor o repositorio
4. **Verificación** — requiere infraestructura de hash/firma

## Próximos pasos

1. **Fase 2.1:** MiniAppManager (descarga, verificación, instalación)
2. **Fase 2.2:** MiniAppInterpreter (YAML → Compose)
3. **Fase 2.3:** MiniAppRegistry (gestión de mini-apps)
4. **Fase 2.4:** Store interno (API REST)
5. **Fase 2.5:** Interfaz de usuario (store screen)
