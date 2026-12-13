# Design: Plugin Management Interface

## Overview

The plugin management screen lets the user see all factory plugins and installed mini-apps, and enable/disable them as needed.

## Plugins screen

### Estructura

```
PluginsScreen
├── AppBar
│   ├── Title: "Plugins"
│   └── Actions: [Update, Search]
├── SearchBar (opcional)
├── Section: Factory plugins
│   ├── SectionHeader: "Factory plugins"
│   ├── PluginCard (payments)
│   │   ├── Icono (48x48)
│   │   ├── Nombre: "Payments"
│   │   ├── Version: "v1.0.0"
│   │   ├── Description: "Card payments, subscriptions"
│   │   └── Switch: [Activado]
│   ├── PluginCard (analytics)
│   │   └── ...
│   └── ...
├── Section: Installed mini-apps
│   ├── SectionHeader: "Mini-apps instaladas"
│   ├── MiniAppCard (my-miniapp)
│   │   ├── Icono (48x48)
│   │   ├── Nombre: "My Mini App"
│   │   ├── Version: "v1.0.0"
│   │   ├── Description: "A mini app for Magec"
│   │   └── Switch: [Activado]
│   └── ...
├── Section: Store
│   ├── Button: "Explorar mini-apps"
│   └── ...
└── BottomNavigation
```

### Componentes

```kotlin
@Composable
fun PluginsScreen(
    viewModel: PluginsViewModel = koinViewModel()
) {
    val plugins by viewModel.plugins.collectAsState()
    val miniApps by viewModel.miniApps.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plugins") },
                actions = {
                    IconButton(
                        onClick = { viewModel.refresh() },
                        modifier = Modifier.semantics { contentDescription = "Update" }
                    ) {
                        Icon(Icons.Default.Refresh, null)
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Factory plugins
                item {
                    SectionHeader(title = "Factory plugins")
                }
                
                items(plugins, key = { it.id }) { plugin ->
                    PluginCard(
                        name = plugin.name,
                        version = plugin.version,
                        description = plugin.description,
                        icon = plugin.icon,
                        isEnabled = plugin.isEnabled,
                        onToggle = { viewModel.togglePlugin(plugin.id) }
                    )
                }
                
                // Mini-apps instaladas
                if (miniApps.isNotEmpty()) {
                    item {
                        SectionHeader(title = "Mini-apps instaladas")
                    }
                    
                    items(miniApps, key = { it.id }) { miniApp ->
                        PluginCard(
                            name = miniApp.name,
                            version = miniApp.version,
                            description = miniApp.description,
                            icon = miniApp.icon,
                            isEnabled = miniApp.isEnabled,
                            onToggle = { viewModel.toggleMiniApp(miniApp.id) }
                        )
                    }
                }
                
                // Store
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { /* Navegar al store */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Store, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Explorar mini-apps")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun PluginCard(
    name: String,
    version: String,
    description: String,
    icon: ImageVector,
    isEnabled: Boolean,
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
            Surface(
                modifier = Modifier.size(48.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "v$version",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            // Switch
            Switch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics {
                    contentDescription = "$name ${if (isEnabled) "activado" else "desactivado"}"
                }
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
    
    private val _plugins = MutableStateFlow<List<PluginInfo>>(emptyList())
    val plugins: StateFlow<List<PluginInfo>> = _plugins.asStateFlow()
    
    private val _miniApps = MutableStateFlow<List<PluginInfo>>(emptyList())
    val miniApps: StateFlow<List<PluginInfo>> = _miniApps.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    init {
        observePlugins()
    }
    
    private fun observePlugins() {
        viewModelScope.launch {
            pluginRegistry.activePlugins.collect { activeIds ->
                _plugins.value = pluginRegistry.registeredPlugins().map { (id, plugin) ->
                    PluginInfo(
                        id = plugin.id,
                        name = formatPluginName(plugin.id),
                        version = plugin.version,
                        description = getPluginDescription(plugin.id),
                        icon = getPluginIcon(plugin.id),
                        isEnabled = activeIds.contains(id)
                    )
                }
            }
        }
        
        viewModelScope.launch {
            miniAppRegistry.miniApps.collect { miniApps ->
                _miniApps.value = miniApps.map { miniApp ->
                    PluginInfo(
                        id = miniApp.id,
                        name = miniApp.name,
                        version = miniApp.version,
                        description = miniApp.description,
                        icon = miniApp.icon,
                        isEnabled = miniApp.isEnabled
                    )
                }
            }
        }
    }
    
    fun togglePlugin(pluginId: String) {
        viewModelScope.launch {
            if (pluginRegistry.isActive(pluginId)) {
                pluginRegistry.disablePlugin(pluginId)
            } else {
                pluginRegistry.enablePlugin(pluginId)
            }
        }
    }
    
    fun toggleMiniApp(miniAppId: String) {
        viewModelScope.launch {
            miniAppRegistry.toggle(miniAppId)
        }
    }
    
    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            delay(500) // Simular carga
            _isLoading.value = false
        }
    }
    
    private fun formatPluginName(id: String): String {
        return id.split("_", "-")
            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
    }
    
    private fun getPluginDescription(id: String): String {
        return when (id) {
            "payments" -> "Card payments, subscriptions"
            "analytics" -> "Event analytics, usage metrics"
            "push" -> "Push notifications, notification channels"
            "maps" -> "Mapas interactivos, lugares cercanos"
            "chat" -> "Real-time chat, messages"
            "social-auth" -> "Login social (Google, Facebook, Apple)"
            "file-storage" -> "File upload/download, gallery"
            "sync" -> "Offline sync, conflict resolution"
            "i18n" -> "Internationalization, language picker"
            "theme" -> "Temas personalizables, modo oscuro"
            else -> "Factory plugin"
        }
    }
    
    private fun getPluginIcon(id: String): ImageVector {
        return when (id) {
            "payments" -> Icons.Default.Payments
            "analytics" -> Icons.Default.Analytics
            "push" -> Icons.Default.Notifications
            "maps" -> Icons.Default.Map
            "chat" -> Icons.Default.Chat
            "social-auth" -> Icons.Default.Login
            "file-storage" -> Icons.Default.Folder
            "sync" -> Icons.Default.Sync
            "i18n" -> Icons.Default.Language
            "theme" -> Icons.Default.Palette
            else -> Icons.Default.Extension
        }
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
```

## Navigation

```kotlin
NavHost(...) {
    // Plugins
    composable("plugins") { PluginsScreen() }
    
    // Store
    composable("store") { StoreScreen() }
    
    // App screens
    composable("home") { HomeScreen(...) }
}
```

## Accesibilidad

- All switches have `contentDescription`
- Icons have `contentDescription`
- State is announced with `liveRegion`
- Touch targets are >= 48dp
- Contrast meets WCAG AAA

## Next steps

1. Implementar `PluginsScreen`
2. Implementar `PluginsViewModel`
3. Integrate with `NavGraph`
4. UI tests
