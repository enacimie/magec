# Arquitectura de Plugins de Fábrica

## Visión general

Los plugins de fábrica son módulos compilados en el APK que aportan funcionalidad completa y lista para usar. Cada plugin vive en su propio módulo Gradle publicable (`runtime/plugins/magec-plugin-*`) y **solo se compila si la app lo declara en `app.yaml`** — ver "Compilación por necesidad (gating)". Este documento describe la arquitectura técnica del sistema.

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
           └── plugin.configure(mapOf("clave" to "valor", ...))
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

## Compilación por necesidad (gating)

Todo módulo de plataforma (plugins de fábrica y runtime de mini-apps) es un
AAR independiente que **solo se compila si la app lo declara** en `app.yaml`.

```
runtime/
├── magec-runtime-android/          # core: SPI, registry, theme, data, ui
├── magec-miniapp-android/          # capacidad `miniapps`
└── plugins/
    ├── magec-plugin-payments/      # id: payments
    ├── magec-plugin-analytics/     # id: analytics
    └── ... (10 plugins)
```

`PluginCatalog` (`dsl/magec-dsl-model`) es la única fuente de verdad:
id → artefacto Maven + módulo + paquete + clase. El pipeline resuelve:

1. **Validación** (`SemanticValidator`): un id fuera del catálogo, duplicado o
   con `source` no soportado es error bloqueante (no warning).
2. **Modo artefacto** (mavenLocal con los AAR publicados): el proyecto generado
   declara `implementation("com.magec:<artifactId>:0.3.0")` solo por cada
   plugin declarado.
3. **Modo fuentes** (sin AARs): se copian al proyecto generado únicamente las
   fuentes del core y de los módulos declarados. Nada más se compila. Las
   fuentes se buscan por orden de confianza: checkout de desarrollo
   (`MAGEC_RUNTIME_DIR` o un `runtime/` hermano) → **bundle embebido en el
   CLI** (versionado con él) → caché instalada en `~/.magec/runtime`. La caché
   lleva un marcador `.runtime-version`; `magec doctor` la delata cuando está
   desincronizada y `--fix` la purga y reinstala.
4. **AppGenerator**: registra en `initializePlugins()` solo las clases del
   catálogo declaradas; `miniapps` no tiene clase — activa la DI de mini-apps
   y las rutas dinámicas del NavGraph.
5. **Componentes de manifiesto**: el catálogo puede declarar `manifestXml`
   (receivers, providers…) y el pipeline lo emite dentro de `<application>`.
   Es necesario porque el modo copia solo copia fuentes Kotlin: los
   manifiestos de los módulos no viajan, así que el catálogo es la única
   fuente que funciona en ambos modos (así se declaran `AlarmReceiver` y
   `BootReceiver` de `alarms`).

Mini-apps (capacidad `miniapps`): paquetes de datos (ZIP con `manifest.json`
+ `screens/*.yaml`) instalados en runtime. Sus pantallas usan el mismo
vocabulario que `app.yaml` (`actions:`, `type: plugin`, params con `=campo` y
`${result.clave}`) y despachan contra el `PluginRegistry` real del anfitrión.
La instalación verifica `uses:` + los plugins referenciados por las pantallas
contra `PluginRegistry.registeredIds()` (hash SHA-256 + firma ECDSA desde
red; los paquetes en `assets/miniapps` van firmados por el propio APK); un
intento fallido se deshace por completo. Ejemplo: `examples/miniapps/dibujo-ia`.

Consecuencia verificada: una app sin `plugins:` no contiene ninguna clase de
plugin ni del runtime de mini-apps en su APK.

### Declarar un plugin en app.yaml

```yaml
plugins:
  - id: payments            # id del catálogo
    version: "1.0.0"
    config:
      currency: "EUR"
  - id: miniapps            # capacidad: runtime de mini-apps (datos, no código)
    version: "1.0.0"
```

### Pantallas de plugin (`type: plugin`)

Un plugin puede aportar pantallas completas. La app las declara y el NavGraph
las renderiza vía `PluginScreenRoute` (sin ViewModel generado):

```yaml
plugins:
  - id: sensors
    version: "1.0.0"
    config: {rate: game, smoothing: "5"}

screens:
  Sensores:
    type: plugin
    plugin: sensors
    screen: live
    # params: {modo: "completo"}   # opcional; la pantalla debe soportarlos

navigation:
  type: bottomTabs
  tabs:
    - {label: Sensores, icon: place, route: Sensores}
```

Los plugins pueden exigir `config:` obligatoria (`requiredConfig` del
catálogo: `payments.checkoutUrl`, `i18n.languages`) — declararlos sin ella es
error de build. Los anunciados sin implementación real (`push`, `social-auth`,
`chat`, `sync`) están en `PluginCatalog.unavailable` y declararlos es error
bloqueante con el motivo, nunca un éxito falso.

Validación bloqueante: el plugin debe estar declarado, la pantalla debe existir
en su catálogo, y los `params` de ruta no se admiten en pantallas de plugin
(se usa `params:` de la pantalla). Los permisos Android que necesita un plugin
(p. ej. `ACTIVITY_RECOGNITION` de `sensors`) se añaden al manifest solo si el
plugin está declarado.

### Plugins con pantallas y acciones

| id | Pantallas | Acciones | Eventos (F3) / Componentes (F4) |
|----|-----------|----------|-------------------------------|
| `keyvalue` | `store` | `get`, `set`, `remove`, `clearAll` | — |
| `tts` | `speak` | `speak`, `stop` | `done` |
| `sensors` | `live` | `start`, `stop`, `read` | `motion` |
| `canvas` | `draw` | `clear`, `undo`, `setColor`, `toBase64` | — |
| `http` | — | `get`, `post` (con `jsonpath`) | — |
| `openai` | `chat` | `converse` (texto+imagen+vídeo), `reset`, `transcribe`, `speak`, `generateImage`, `generateVideo` | — |
| `speech` | `listen` | `listen`, `isAvailable` | — |
| `sound` | `pad` | `tone`, `play`, `stop`, `vibrate` | — |
| `camera` | `capture` | `toBase64`, `info` | — |
| `media` | `player` | `play`, `pause`, `resume`, `stop`, `seek`, `state` | `completed` |
| `translate` | — | `text`, `model`, `languages` | — |
| `webview-plus` | `browser` | `load`, `evalJs`, `goBack`, `blockHosts` | — |
| `alarms` | `reminders` | `schedule`, `cancel`, `cancelAll`, `list`, `notify` | — |
| `payments` | `checkout` | `checkout` | — |
| `analytics` | `dashboard` | `track`, `screenView`, `clear` | — |
| `palette` | — | — | `swatches` (props: `field`, `colors`, `columns`, `selected`) |
| … | … | … (ver `PluginCatalog` para la lista completa) |

### Invocar acciones desde app.yaml (`type: call`)

Los botones de detail/form/wizard pueden llamar acciones de plugins, con
resultados enlazables:

```yaml
actions:
  - type: call
    label: "Leer en voz alta"
    plugin: tts
    action: speak
    params: {text: "=title"}          # SEL sobre el estado de la pantalla
    onSuccess:
      - {type: set, field: spoken, value: "${result.text}"}
    onError:
      - {type: back}
```

- **Params**: literal, `=expresión SEL`, o `${result.<clave>}` (solo cadenas).
- **Cadenas**: `call` (anidado), `set` (tipado; detail `setField`, form
  `setFromResult`), `navigate`, `back`, `openUrl`, `share`, `showSnackbar`.
- **Sin `onError`**: el error del plugin se muestra en un snackbar.
- **Validación bloqueante**: plugin declarado, acción existente en el catálogo,
  campo destino existente, plantillas solo dentro de cadenas, `call` solo en
  detail/form/wizard (list/dashboard/settings llegarán después).

### Suscribirse a eventos (`events:`, F3)

Las pantallas detail/form pueden coleccionar flujos de plugins mientras están
en composición y ejecutar `onEvent` con `${event.<clave>}`:

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    events:
      - plugin: sensors
        event: motion
        throttleMs: "2000"     # muestreo: intervalo mínimo entre ejecuciones
        onEvent:
          - {type: set, field: lectura, value: "${event.accelerometerX}"}
```

- **Registro**: `PluginRegistry.registerEvent("plugin.evento", flow)` /
  `getEvent()` / `registeredEvents()`. Los flujos emiten el mapa plano
  (mismas claves que las acciones).
- **Codegen**: un `LaunchedEffect` por suscripción; `throttleMs > 0` aplica
  `sample()`; evento ausente → snackbar honesto. Las cadenas de `onEvent`
  usan variables propias (`event0`, `event0Result0`) para no chocar con las
  de botones (`pluginResult0`).
- **Eventos reales**: `tts.done` (`{text}` al terminar una locución; `stop()`
  manual no emite), `sensors.motion` (mismas claves que `sensors.read`; no
  emite el snapshot vacío inicial), `media.completed` (`{source}` al terminar
  sin `loop`).
- **Validación bloqueante**: evento existente en el catálogo, plugin
  declarado, `throttleMs` 0..60000 (`sensors.motion` exige ≥ 100),
  `onEvent` no vacío, `${event.x}` solo en `onEvent`, `${result.x}` solo con
  resultado en ámbito.
- **Mini-apps**: mismo vocabulario (`events:` en pantallas detail/form/
  wizard); la instalación valida contra `registeredEvents()` del anfitrión.

### Permisos runtime (`requestPermission`, F5)

Botones de detail/form que muestran el diálogo real del sistema:

```yaml
- type: requestPermission
  label: Permitir cámara
  permission: camera
  onSuccess: [{type: set, field: estado, value: "concedido"}]
  onError: [{type: showSnackbar, message: "Sin cámara no hay foto"}]
```

- **Fuente única**: `KnownPermissions` (nombres cortos + manifiestos
  solicitables; espejo `MiniAppPermissions` en el runtime de mini-apps).
- **Codegen**: `checkSelfPermission` inicial (no se repide lo concedido),
  `rememberLauncherForActivityResult(RequestPermission())`, ramas en
  `actionScope.launch` con el mismo vocabulario de cadenas que `call`
  (pero sin `${result.x}`: el permiso no produce mapa); `POST_NOTIFICATIONS`
  en API < 33 = concedido; denegación sin `onError` = snackbar honesto.
  Los ViewModel generan `setFromResult`/`setField` cuando hay permisos
  aunque no haya botones `call`.
- **Validación bloqueante**: permiso resoluble y solicitable (los de
  instalación se conceden solos: pedirlos sería un no-op silencioso),
  declarado en `use:` o aportado por un plugin declarado (si no, el diálogo
  nunca aparecería), solo detail/form, `onSuccess`/`onError` también
  válidos en `requestPermission` (además de `call`).
- **Mini-apps**: mismo vocabulario; el host renderiza el botón con launcher
  y ejecuta las ramas con entorno fresco; la instalación valida contra los
  permisos reales del manifiesto del anfitrión (leídos de su PackageManager)
  con rollback; peticiones anidadas rechazadas (el ejecutor no tiene
  launcher: responde con snackbar honesto si llegara una).

### Componentes embebidos (`fields:` con `component:`, F4)

`fields:` de form/detail mezcla nombres de campo y componentes, en orden:

```yaml
fields:
  - title
  - component: {plugin: palette, component: swatches, props: {field: color}}
```

- **Contrato**: `PluginComponent` (`id`, `propKeys`, `@Composable render(props,
  onEvent)`); registro `registerComponent/getComponent/registeredComponents`.
- **Codegen**: resuelve `"plugin/componente"` en el registro (ausente →
  texto de error honesto, nunca crash); props estáticas del YAML + `selected`
  con el valor vivo del campo; `select` escribe vía `setFromResult` (form) o
  `setField` (detail). Los ViewModel generan esos setters cuando hay
  componentes aunque no haya botones `call`.
- **Validación bloqueante**: componente existente, plugin declarado, prop
  `field` con campo real no computed, props conocidas, solo form/detail.
  Los nombres planos desconocidos también fallan (antes se silenciaban).
- **Mini-apps**: mismo vocabulario; la instalación valida contra
  `registeredComponentProps()` del anfitrión.

### Añadir un plugin de fábrica nuevo

1. Crear `runtime/plugins/magec-plugin-<id>` con `id("magec.android-feature")`
   y su namespace.
2. Implementar `<Id>Plugin : MagecPlugin` en `com.magec.runtime.plugins.<pkg>`.
3. Añadir la entrada en `PluginCatalog`.
4. Declararlo en el `app.yaml` que lo use — nada más se compila.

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
        
        // Solo plugins declarados en app.yaml (gating de compilación)
        val payments = PaymentsPlugin()
        payments.configure(mapOf("currency" to "USD", "environment" to "test"))
        registry.registerPlugin(payments)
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
