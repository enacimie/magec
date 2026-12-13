# Design: Plugin Management Interface

## Overview

The plugin management interface lets the user enable/disable factory plugins and installed mini-apps. It is an in-app screen showing all available plugins and their state.

## Plugin management screen

### Estructura

```
PluginsScreen
├── AppBar
│   ├── Title: "Plugins"
│   └── Actions: [Update]
├── Section: Factory plugins
│   ├── PluginCard (payments)
│   │   ├── Icono
│   │   ├── Nombre: "Payments"
│   │   ├── Version: "1.0.0"
│   │   ├── Description: "Card payments, subscriptions"
│   │   └── Switch: [Activado]
│   ├── PluginCard (analytics)
│   │   └── ...
│   └── ...
├── Section: Installed mini-apps
│   ├── MiniAppCard (my-miniapp)
│   │   ├── Icono
│   │   ├── Nombre: "My Mini App"
│   │   ├── Version: "1.0.0"
│   │   ├── Description: "A mini app for Magec"
│   │   └── Switch: [Activado]
│   └── ...
└── Section: Internal store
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
                        Icon(Icons.Default.Refresh, "Update")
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
            // Factory plugins
            item {
                Text(
                    text = "Factory plugins",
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
        // Update state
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

## NavGraph integration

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

- All switches have `contentDescription`
- Icons have `contentDescription`
- State is announced with `liveRegion`
- Touch targets are >= 48dp

## Next steps

1. Implementar `PluginsScreen`
2. Implementar `PluginsViewModel`
3. Integrate with `NavGraph`
4. UI tests
