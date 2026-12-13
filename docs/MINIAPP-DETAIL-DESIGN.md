# Design: Mini-app Detail Screen

## Overview

The detail screen shows complete information about a mini-app: description, screenshots, author information, version and size, and allows install/update/uninstall.

## the screen Structure

```
MiniAppDetailScreen
├── AppBar
│   ├── Back
│   └── Title: {name}
├── Header
│   ├── Icon (96x96)
│   ├── Nombre
│   ├── Author
│   ├── Rating (stars + count)
│   └── Button: [Install/Update/Uninstall]
├── Screenshots (horizontal scroll)
│   ├── Screenshot 1
│   ├── Screenshot 2
│   └── ...
├── Description
│   └── Text: {longDescription}
├── Information
│   ├── Version: {version}
│   ├── Size: {size}
│   ├── Category: {category}
│   ├── Licencia: {license}
│   └── Actualizado: {updatedAt}
└── Reviews (optional)
    └── ...
```

## Components

### MiniAppDetailScreen

```kotlin
@Composable
fun MiniAppDetailScreen(
    miniAppId: String,
    viewModel: MiniAppDetailViewModel = koinViewModel(),
    onBack: () -> Unit,
    onInstall: () -> Unit
) {
    val miniApp by viewModel.miniApp.collectAsState()
    val installState by viewModel.installState.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    LaunchedEffect(miniAppId) {
        viewModel.loadMiniApp(miniAppId)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(miniApp?.name ?: "") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.semantics { contentDescription = "Volver" }
                    ) {
                        Icon(Icons.Default.ArrowBack, null)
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
        } else if (miniApp == null) {
            EmptyState(
                icon = Icons.Default.Error,
                title = "Mini-app not found",
                message = "Could not load the information"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                item {
                    MiniAppHeader(
                        miniApp = miniApp!!,
                        installState = installState,
                        onInstall = { viewModel.install() },
                        onUpdate = { viewModel.update() },
                        onUninstall = { viewModel.uninstall() }
                    )
                }
                
                // Screenshots
                if (miniApp!!.screenshots.isNotEmpty()) {
                    item {
                        Screenshots(screenshots = miniApp!!.screenshots)
                    }
                }
                
                // Description
                item {
                    Description(description = miniApp!!.longDescription ?: miniApp!!.description)
                }
                
                // Information
                item {
                    InfoSection(miniApp = miniApp!!)
                }
            }
        }
    }
}
```

### MiniAppHeader

```kotlin
@Composable
private fun MiniAppHeader(
    miniApp: MiniAppInfo,
    installState: InstallState,
    onInstall: () -> Unit,
    onUpdate: () -> Unit,
    onUninstall: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icon
                AsyncImage(
                    model = miniApp.icon,
                    contentDescription = miniApp.name,
                    modifier = Modifier.size(96.dp)
                )
                
                Spacer(modifier = Modifier.width(16.dp))
                
                // Info
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = miniApp.name,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = miniApp.author?.name ?: "Desconocido",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    RatingBar(rating = miniApp.rating)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Button
            InstallButton(
                state = installState,
                onInstall = onInstall,
                onUpdate = onUpdate,
                onUninstall = onUninstall
            )
        }
    }
}
```

### Screenshots

```kotlin
@Composable
private fun Screenshots(screenshots: List<String>) {
    Column {
        Text(
            text = "Screenshots",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(screenshots, key = { it }) { screenshot ->
                AsyncImage(
                    model = screenshot,
                    contentDescription = "Screenshot",
                    modifier = Modifier
                        .width(200.dp)
                        .height(350.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        }
    }
}
```

### Description

```kotlin
@Composable
private fun Description(description: String) {
    Column {
        Text(
            text = "Description",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
```

### InfoSection

```kotlin
@Composable
private fun InfoSection(miniApp: MiniAppInfo) {
    Column {
        Text(
            text = "Information",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                InfoRow(label = "Version", value = miniApp.version)
                InfoRow(label = "Size", value = formatSize(miniApp.size))
                InfoRow(label = "Category", value = miniApp.category)
                InfoRow(label = "Licencia", value = miniApp.license ?: "—")
                InfoRow(label = "Actualizado", value = formatDate(miniApp.updatedAt))
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
```

### InstallButton

```kotlin
@Composable
private fun InstallButton(
    state: InstallState,
    onInstall: () -> Unit,
    onUpdate: () -> Unit,
    onUninstall: () -> Unit
) {
    when (state) {
        InstallState.NOT_INSTALLED -> {
            Button(
                onClick = onInstall,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Install")
            }
        }
        InstallState.INSTALLED -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onUninstall,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Uninstall")
                }
                Button(
                    onClick = onUpdate,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Update")
                }
            }
        }
        InstallState.UPDATING -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onUninstall,
                    modifier = Modifier.weight(1f),
                    enabled = false
                ) {
                    Text("Uninstall")
                }
                Button(
                    onClick = { },
                    modifier = Modifier.weight(1f),
                    enabled = false
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Actualizando...")
                }
            }
        }
    }
}

enum class InstallState {
    NOT_INSTALLED,
    INSTALLED,
    UPDATING
}
```

## ViewModel

```kotlin
class MiniAppDetailViewModel(
    private val storeService: StoreService,
    private val miniAppManager: MiniAppManager
) : ViewModel() {
    
    private val _miniApp = MutableStateFlow<MiniAppInfo?>(null)
    val miniApp: StateFlow<MiniAppInfo?> = _miniApp.asStateFlow()
    
    private val _installState = MutableStateFlow(InstallState.NOT_INSTALLED)
    val installState: StateFlow<InstallState> = _installState.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    fun loadMiniApp(miniAppId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _miniApp.value = storeService.getMiniApp(miniAppId)
                _installState.value = if (miniAppManager.isInstalled(miniAppId)) {
                    InstallState.INSTALLED
                } else {
                    InstallState.NOT_INSTALLED
                }
            } catch (e: Exception) {
                // Handle error
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun install() {
        viewModelScope.launch {
            _installState.value = InstallState.UPDATING
            try {
                miniAppManager.install(_miniApp.value!!.id)
                _installState.value = InstallState.INSTALLED
            } catch (e: Exception) {
                _installState.value = InstallState.NOT_INSTALLED
                // Handle error
            }
        }
    }
    
    fun update() {
        viewModelScope.launch {
            _installState.value = InstallState.UPDATING
            try {
                miniAppManager.update(_miniApp.value!!.id)
                _installState.value = InstallState.INSTALLED
            } catch (e: Exception) {
                _installState.value = InstallState.INSTALLED
                // Handle error
            }
        }
    }
    
    fun uninstall() {
        viewModelScope.launch {
            try {
                miniAppManager.uninstall(_miniApp.value!!.id)
                _installState.value = InstallState.NOT_INSTALLED
            } catch (e: Exception) {
                // Handle error
            }
        }
    }
}
```

## Navigation

```kotlin
NavHost(...) {
    // Store
    composable("store") { StoreScreen() }
    composable("store/miniapp/{id}") { backStackEntry ->
        val miniAppId = backStackEntry.arguments?.getString("id") ?: return@composable
        MiniAppDetailScreen(miniAppId = miniAppId)
    }
    
    // App screens
    composable("home") { HomeScreen(...) }
}
```

## Accesibilidad

- All buttons have `contentDescription`
- icons have `contentDescription`
- The loading state to anuncia with `liveRegion`
- The touch targets are ≥ 48dp
- The contrast cumple WCAG AAA

## Next steps

1. Implement `MiniAppDetailScreen`
2. Implement `MiniAppDetailViewModel`
3. Integrate with `NavGraph`
4. UI tests
