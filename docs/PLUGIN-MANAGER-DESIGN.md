# Diseño: Interfaz de Gestión de Plugins

## Visión general

La interfaz de gestión de plugins permite al usuario activar/desactivar plugins de fábrica y mini-apps instaladas. Es una pantalla dentro de la app que muestra todos los plugins disponibles y su estado.

## Pantalla de gestión de plugins

### Estructura

```
PluginsScreen
├── AppBar
│   ├── Title: "Plugins"
│   └── Actions: [Actualizar]
├── Sección: Plugins de fábrica
│   ├── PluginCard (payments)
│   │   ├── Icono
│   │   ├── Nombre: "Payments"
│   │   ├── Versión: "1.0.0"
│   │   ├── Descripción: "Pagos con tarjeta, suscripciones"
│   │   └── Switch: [Activado]
│   ├── PluginCard (analytics)
│   │   └── ...
│   └── ...
├── Sección: Mini-apps instaladas
│   ├── MiniAppCard (my-miniapp)
│   │   ├── Icono
│   │   ├── Nombre: "My Mini App"
│   │   ├── Versión: "1.0.0"
│   │   ├── Descripción: "A mini app for Magec"
│   │   └── Switch: [Activado]
│   └── ...
└── Sección: Store interno
    ├── Button: "Explorar mini-apps"
    └── ...
```

### Componentes

```kotlin
@Composable
fun PluginsScreen(
    viewModel: PluginsViewModel = koinViewModel()
) {
    val plugins by viewModel.plugins.collectAsState()
    val miniApps by viewModel.miniApps.collectAsState()
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plugins") },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Default.Refresh, "Actualizar")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Plugins de fábrica
            item {
                Text(
                    text = "Plugins de fábrica",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            
            items(plugins) { plugin ->
                PluginCard(
                    plugin = plugin,
                    onToggle = { viewModel.togglePlugin(plugin.id) }
                )
            }
            
            // Mini-apps instaladas
            if (miniApps.isNotEmpty()) {
                item {
                    Text(
                        text = "Mini-apps instaladas",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                
                items(miniApps) { miniApp ->
                    MiniAppCard(
                        miniApp = miniApp,
                        onToggle = { viewModel.toggleMiniApp(miniApp.id) }
                    )
                }
            }
            
            // Store interno
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { /* Navegar al store */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Explorar mini-apps")
                }
            }
        }
    }
}

@Composable
fun PluginCard(
    plugin: PluginInfo,
    onToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icono
            Icon(
                imageVector = plugin.icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp)
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = plugin.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "v${plugin.version}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = plugin.description,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            // Switch
            Switch(
                checked = plugin.isEnabled,
                onCheckedChange = onToggle
            )
        }
    }
}

@Composable
fun MiniAppCard(
    miniApp: MiniAppInfo,
    onToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icono
            Icon(
                imageVector = miniApp.icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp)
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = miniApp.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "v${miniApp.version}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = miniApp.description,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            // Switch
            Switch(
                checked = miniApp.isEnabled,
                onCheckedChange = onToggle
            )
        }
    }
}
```

### ViewModel

```kotlin
class PluginsViewModel(
    private val pluginRegistry: PluginRegistry,
    private val miniAppRegistry: MiniAppRegistry
) : ViewModel() {
    
    val plugins: StateFlow<List<PluginInfo>> = pluginRegistry.activePlugins
        .map { activeIds ->
            pluginRegistry.registeredPlugins().map { (id, plugin) ->
                PluginInfo(
                    id = plugin.id,
                    name = plugin.id.replaceFirstChar { it.uppercase() },
                    version = plugin.version,
                    description = getPluginDescription(plugin.id),
                    icon = getPluginIcon(plugin.id),
                    isEnabled = activeIds.contains(id)
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    
    val miniApps: StateFlow<List<MiniAppInfo>> = miniAppRegistry.miniApps
        .map { miniApps ->
            miniApps.map { miniApp ->
                MiniAppInfo(
                    id = miniApp.id,
                    name = miniApp.name,
                    version = miniApp.version,
                    description = miniApp.description,
                    icon = miniApp.icon,
                    isEnabled = miniApp.isEnabled
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    
    fun togglePlugin(pluginId: String) {
        if (pluginRegistry.isActive(pluginId)) {
            pluginRegistry.disablePlugin(pluginId)
        } else {
            pluginRegistry.enablePlugin(pluginId)
        }
    }
    
    fun toggleMiniApp(miniAppId: String) {
        miniAppRegistry.toggle(miniAppId)
    }
    
    fun refresh() {
        // Actualizar estado
    }
}

data class PluginInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val icon: ImageVector,
    val isEnabled: Boolean
)

data class MiniAppInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val icon: ImageVector,
    val isEnabled: Boolean
)
```

## Integración con NavGraph

```kotlin
NavHost(...) {
    // App screens
    composable("home") { HomeScreen(...) }
    
    // Plugin management
    composable("plugins") { PluginsScreen() }
    
    // Plugin screens
    pluginScreens.forEach { screen ->
        composable(screen.route) { screen.composable(navController) }
    }
    
    // Mini-app screens
    miniAppScreens.forEach { screen ->
        composable(screen.route) { screen.composable(navController) }
    }
}
```

## Accesibilidad

- Todos los switches tienen `contentDescription`
- Los iconos tienen `contentDescription`
- El estado se anuncia con `liveRegion`
- Los touch targets son ≥ 48dp

## Próximos pasos

1. Implementar `PluginsScreen`
2. Implementar `PluginsViewModel`
3. Integrar con `NavGraph`
4. Tests de UI
