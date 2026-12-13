# Factory Plugin Architecture

## Overview

Factory plugins are modules compiled into the APK that bring complete, ready-to-use functionality. Each plugin lives in its own publishable Gradle module (`runtime/plugins/magec-plugin-*`) and **is compiled only if the app declares it in `app.yaml`** - see "Compile-by-need (gating)". This document describes the technical architecture of the system.

## Main components

### 1. MagecPlugin (interface)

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

**Responsibilities:**
- Identify the plugin (`id`, `version`)
- Register extensions in `PluginRegistry`
- Provide screens to `NavGraph`
- Provide configuration

### 2. PluginRegistry

```kotlin
class PluginRegistry {
    // Plugin management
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

**Responsibilities:**
- Register factory plugins
- Manage enable/disable
- Provide access to extensions
- Reactive state (`StateFlow`)

### 3. PluginScreen

```kotlin
data class PluginScreen(
    val route: String,
    val label: String,
    val composable: @Composable (navController: NavController) -> Unit
)
```

**Responsibilities:**
- Define a plugin screen
- Navigation route
- Compose composable

### 4. PluginConfig

```kotlin
interface PluginConfig {
    val values: Map<String, String>
}
```

**Responsibilities:**
- Declarative plugin configuration
- Key-value pairs

## Boot flow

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

## Navigation flow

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

**Generated code in NavGraph.kt:**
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

## Action flow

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

## Compile-by-need (gating)

Every platform module (factory plugins and the mini-app runtime) is an
independent AAR that is **compiled only if the app declares it** in `app.yaml`.

```
runtime/
├── magec-runtime-android/          # core: SPI, registry, theme, data, ui
├── magec-miniapp-android/          # capacidad `miniapps`
└── plugins/
            ├── magec-plugin-payments/      # id: payments
    ├── magec-plugin-analytics/     # id: analytics
            └── ... (10 plugins)
```

`PluginCatalog` (`dsl/magec-dsl-model`) is the single source of truth:
id -> Maven artifact + module + package + class. The pipeline resolves:

1. **Validation** (`SemanticValidator`): an id outside the catalog, a duplicate, or
      an unsupported `source` is a blocking error (not a warning).
2. **Artifact mode** (mavenLocal with the published AARs): the generated project
   declares `implementation("com.magec:<artifactId>:0.3.0")` only per declared
   plugin.
3. **Sources mode** (no AARs): only the sources of the core and the declared
   modules are copied into the generated project. Nothing else is compiled. The
   sources are searched by trust order: development checkout
   (`MAGEC_RUNTIME_DIR` or a sibling `runtime/`) -> **bundle embedded in the
   CLI** (versioned with it) -> installed cache in `~/.magec/runtime`. The cache
   carries a `.runtime-version` marker; `magec doctor` flags it when it is
   out of sync and `--fix` purges and reinstalls it.
4. **AppGenerator**: registers in `initializePlugins()` only the classes declared
   in the catalog; `miniapps` has no class - it activates the mini-app DI
   and the NavGraph dynamic routes.
5. **Manifest components**: the catalog can declare `manifestXml`
   (receivers, providers...) and the pipeline emits it inside `<application>`.
   This is necessary because copy mode only copies Kotlin sources: the module
   manifests do not travel, so the catalog is the only
   source that works in both modes (this is how `AlarmReceiver` and
   `BootReceiver` of `alarms` are declared).

Mini-apps (the `miniapps` capability): data packages (ZIP with `manifest.json`
+ `screens/*.yaml`) installed at runtime. Their screens use the same
vocabulary as `app.yaml` (`actions:`, `type: plugin`, params with `=campo` and
`${result.clave}`) and dispatch against the host's real `PluginRegistry`.
The installation verifies `uses:` + the plugins referenced by the screens
against `PluginRegistry.registeredIds()` (SHA-256 hash + ECDSA signature from
the network; the packages in `assets/miniapps` are signed by the APK itself); a
failed attempt is fully rolled back. Example: `examples/miniapps/dibujo-ia`.

Verified consequence: an app without `plugins:` contains no plugin class
and no mini-app runtime class in its APK.

### Declaring a plugin in app.yaml

```yaml
plugins:
  - id: payments            # id from the catalog
    version: "1.0.0"
    config:
      currency: "EUR"
  - id: miniapps            # capability: mini-app runtime (data, not code)
    version: "1.0.0"
```

### Plugin screens (`type: plugin`)

A plugin can provide full screens. The app declares them and the NavGraph
renders them via `PluginScreenRoute` (no generated ViewModel):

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
        # params: {modo: "completo"}   # optional; the screen must support them

navigation:
  type: bottomTabs
  tabs:
    - {label: Sensores, icon: place, route: Sensores}
```

Plugins can require mandatory `config:` (the catalog's `requiredConfig`:
`payments.checkoutUrl`, `i18n.languages`) - declaring them without it is
a build error. The announced-but-unimplemented ones (`push`, `social-auth`,
`chat`, `sync`) are in `PluginCatalog.unavailable` and declaring them is a
blocking error with the reason, never a false success.

Blocking validation: the plugin must be declared, the screen must exist
in its catalog, and route `params` are not accepted on plugin screens
(the screen's own `params:` is used). The Android permissions a plugin needs
(e.g. `ACTIVITY_RECOGNITION` of `sensors`) are added to the manifest only if the
plugin is declared.

### Plugins with screens and actions

| id | Screens | Actions | Events (F3) / Components (F4) |
|----|-----------|----------|-------------------------------|
| `keyvalue` | `store` | `get`, `set`, `remove`, `clearAll` | — |
| `tts` | `speak` | `speak`, `stop` | `done` |
| `sensors` | `live` | `start`, `stop`, `read` | `motion` |
| `canvas` | `draw` | `clear`, `undo`, `setColor`, `toBase64` | — |
| `http` | — | `get`, `post` (with `jsonpath`) | — |
| `openai` | `chat` | `converse` (text+image+video), `reset`, `transcribe`, `speak`, `generateImage`, `generateVideo` | — |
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
| … | … | … (see `PluginCatalog` for the full list) |

### Invoking actions from app.yaml (`type: call`)

Detail/form/wizard buttons can call plugin actions, with
linkable results:

```yaml
actions:
  - type: call
    label: "Leer en voz alta"
    plugin: tts
    action: speak
        params: {text: "=title"}          # SEL over the screen state
    onSuccess:
      - {type: set, field: spoken, value: "${result.text}"}
    onError:
      - {type: back}
```

- **Params**: literal, `=SEL expression`, or `${result.<key>}` (chains only).
- **Chains**: `call` (nested), `set` (typed; detail `setField`, form
  `setFromResult`), `navigate`, `back`, `openUrl`, `share`, `showSnackbar`.
- **Without `onError`**: the plugin error is shown in a snackbar.
- **Blocking validation**: declared plugin, existing action in the catalog,
  destination field exists, templates only inside chains, `call` only on
  detail/form/wizard (list/dashboard/settings come later).

### Subscribing to events (`events:`, F3)

Detail/form screens can collect plugin flows while they are
in composition and run `onEvent` with `${event.<clave>}`:

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    events:
      - plugin: sensors
        event: motion
                throttleMs: "2000"     # sampling: minimum interval between runs
        onEvent:
          - {type: set, field: lectura, value: "${event.accelerometerX}"}
```

- **Registration**: `PluginRegistry.registerEvent("plugin.event", flow)` /
  `getEvent()` / `registeredEvents()`. The flows emit the flat map
  (same keys as the actions).
- **Codegen**: one `LaunchedEffect` per subscription; `throttleMs > 0` applies
  `sample()`; missing event -> honest snackbar. The `onEvent` chains
  use their own variables (`event0`, `event0Result0`) to avoid clashing with
  the button ones (`pluginResult0`).
- **Real events**: `tts.done` (`{text}` when an utterance finishes; manual `stop()`
  emits nothing), `sensors.motion` (same keys as `sensors.read`; does not
  emit the initial empty snapshot), `media.completed` (`{source}` when it finishes
  without `loop`).
- **Blocking validation**: event exists in the catalog, plugin
  declared, `throttleMs` 0..60000 (`sensors.motion` requires >= 100),
  non-empty `onEvent`, `${event.x}` only in `onEvent`, `${result.x}` only with
  a result in scope.
- **Mini-apps**: same vocabulary (`events:` on detail/form/
  wizard screens); the installation validates against the host's `registeredEvents()`.

### Runtime permissions (`requestPermission`, F5)

Detail/form buttons that show the real system dialog:

```yaml
- type: requestPermission
  label: Permitir cámara
  permission: camera
  onSuccess: [{type: set, field: estado, value: "concedido"}]
  onError: [{type: showSnackbar, message: "Sin cámara no hay foto"}]
```

- **Single source**: `KnownPermissions` (short names + requestable
  manifests; mirror `MiniAppPermissions` in the mini-app runtime).
- **Codegen**: initial `checkSelfPermission` (granted is not re-requested),
  `rememberLauncherForActivityResult(RequestPermission())`, branches in
  `actionScope.launch` with the same chain vocabulary as `call`
  ( but without `${result.x}`: the permission produces no map); `POST_NOTIFICATIONS`
  on API < 33 = granted; denial without `onError` = honest snackbar.
  The ViewModels generate `setFromResult`/`setField` when there are permissions
  even without `call` buttons.
- **Blocking validation**: permission resolvable and requestable (install-time
  ones grant themselves: asking would be a silent no-op),
  declared in `use:` or provided by a declared plugin (otherwise the dialog
  would never appear), detail/form only, `onSuccess`/`onError` also
  valid on `requestPermission` (besides `call`).
- **Mini-apps**: same vocabulary; the host renders the button with a launcher
  and runs the branches with a fresh environment; the installation validates against
  the real permissions of the host's manifest (read from its PackageManager)
  with rollback; nested requests rejected (the executor has no
  launcher: it answers with an honest snackbar if one ever arrives).

### Embedded components (`fields:` with `component:`, F4)

form/detail `fields:` mixes field names and components, in order:

```yaml
fields:
  - title
  - component: {plugin: palette, component: swatches, props: {field: color}}
```

- **Contrato**: `PluginComponent` (`id`, `propKeys`, `@Composable render(props,
  onEvent)`); registro `registerComponent/getComponent/registeredComponents`.
- **Codegen**: resolves `"plugin/component"` in the registry (absent ->
  honest error text, never a crash); static props from the YAML + `selected`
  with the field's live value; `select` writes via `setFromResult` (form) or
  `setField` (detail). The ViewModels generate those setters when there are
  components even without `call` buttons.
- **Blocking validation**: existing component, declared plugin, `field` prop
  with a real non-computed field, known props, form/detail only.
  Unknown plain names also fail (previously they were silenced).
- **Mini-apps**: same vocabulary; the installation validates against
  the host's `registeredComponentProps()`.

### Adding a new factory plugin

1. Create `runtime/plugins/magec-plugin-<id>` with `id("magec.android-feature")`
   and its namespace.
2. Implement `<Id>Plugin : MagecPlugin` in `com.magec.runtime.plugins.<pkg>`.
3. Add the entry in `PluginCatalog`.
4. Declare it in the `app.yaml` that uses it - nothing else is compiled.

## Code generation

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
        
        // Only plugins declared in app.yaml (compile gating)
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

### Adding an action

```kotlin
class MyPlugin : MagecPlugin {
    override fun register(registry: PluginRegistry) {
        registry.registerAction("myplugin.doSomething") { input ->
            val param = input.params["param"] as? String
            // Logic
            ActionResult.Success(mapOf("result" to "ok"))
        }
    }
}
```

### Adding a UI component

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

### Adding a data source

```kotlin
class MyPlugin : MagecPlugin {
    override fun register(registry: PluginRegistry) {
        registry.registerDataSource("myplugin.api", object : DataSource {
            override suspend fun fetch(endpoint: String): Any? {
                                // Fetch logic
            }
        })
    }
}
```

## Security

1. **Configuration validation** - plugins validate their configuration at registration
2. **Isolation** - each plugin has its own action namespace
3. **Permissions** - plugins declare permissions in `manifest.json`
4. **Signature** - factory plugins are signed with the APK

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

## Limitations and mitigations

| Limitation | Mitigation |
|------------|------------|
| Requires recompiling | Document the build process |
| APK size | Lazy loading of resources |
| Not dynamic | Phase 2 with mini-apps |
| Static configuration | Runtime configuration via DataStore |

## Next steps

1. **Phase 1:** Base infrastructure (completed)
2. **Phase 2:** Implement specific plugins
3. **Phase 3:** Integration with NavGraph
4. **Phase 4:** Integration tests
5. **Phase 5:** User documentation
